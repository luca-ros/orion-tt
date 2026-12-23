package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.AccountDTO;
import it.aitho.oriontt.dto.RegisterRequestDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class AccountService {

    // caratteri della password generata: senza 0/O e 1/l/I, che si confondono quando li leggi
    private static final String PASSWORD_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final int PASSWORD_LENGTH = 10;

    private final AccountRepository accountRepository;
    private final PlayerRepository playerRepository;   // serve per creare il Player all'approvazione
    private final PasswordEncoder passwordEncoder;     // BCrypt, creato in PasswordConfig
    private final EmailService emailService;
    private final SecureRandom random = new SecureRandom();   // generatore casuale "sicuro" (non prevedibile)
    private final NotificationService notificationService;
    private final PasswordService passwordService;            // manda il link per scegliere la password

    // constructor injection: Spring passa tutto quello che serve
    public AccountService(AccountRepository accountRepository, PlayerRepository playerRepository,
                          PasswordEncoder passwordEncoder, EmailService emailService,
                          NotificationService notificationService, PasswordService passwordService) {
        this.accountRepository = accountRepository;
        this.playerRepository = playerRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.notificationService = notificationService;
        this.passwordService = passwordService;
    }

    // POST iscrizione: crea un account PENDING (ruolo PLAYER, senza password)
    @Transactional
    public AccountDTO register(RegisterRequestDTO request) {

        String email = request.getEmail().trim().toLowerCase();

        // 1. email già usata → 409 CONFLICT (email è UK nel DB: meglio fermarsi prima del save)
        if (accountRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        // 2. nuovo oggetto Account vuoto (id lo genera il DB al save)
        Account account = new Account();
        account.setFirstName(capitalizeName(request.getFirstName()));
        account.setLastName(capitalizeName(request.getLastName()));
        account.setEmail(email);
        account.setStatus(AccountStatus.PENDING);
        account.setRole(AccountRole.PLAYER);
        account.setCreatedAt(LocalDateTime.now());
        // tessera facoltativa: pulita e validata come in updateMyFitetCard; 409 se è già di un altro account
        String card = cleanFitetCard(request.getFitetCardNumber());
        if (card != null && accountRepository.existsByFitetCardNumber(card)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "FITeT card already used by another account");
        }
        account.setFitetCardNumber(card);

        accountRepository.save(account);    // id null → INSERT nel DB
        // niente approvazione dell'admin: riceve il link, sceglie la password e l'account è attivo
        passwordService.sendLink(account);
        return toDTO(account);              // Account → AccountDTO per la risposta
    }

    // GET /api/accounts?status=PENDING → solo gli account con quello status
    // GET /api/accounts                → tutti (status null = nessun filtro)
    public List<AccountDTO> getAccounts(AccountStatus status) {
        List<Account> accounts = (status == null)
                ? accountRepository.findAll()             // nessun filtro
                : accountRepository.findByStatus(status); // filtro per status

        List<AccountDTO> result = new ArrayList<>();
        for (Account account : accounts) {
            result.add(toDTO(account));                   // mai l'Entity: niente passwordHash nel JSON
        }
        return result;
    }

    // PATCH /api/accounts/{id}/status → approva o rifiuta un'iscrizione
    // @Transactional: UPDATE dell'account + INSERT del player valgono come UN'unica operazione
    // (se una fallisce, il database torna com'era)
    @Transactional
    public AccountDTO updateStatus(Long id, AccountStatus newStatus) {

        // 1. 404 se l'account non esiste
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // 2. 400 se lo status nel body manca o è PENDING (si può solo approvare o rifiutare)
        if (newStatus == null || newStatus == AccountStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be APPROVED or REJECTED");
        }

        // 3. 409 se l'account è già stato approvato o rifiutato
        if (account.getStatus() != AccountStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already " + account.getStatus());
        }

        // data della decisione: vale sia per APPROVED sia per REJECTED, quindi una volta sola qui
        account.setReviewedAt(LocalDateTime.now());

        if (newStatus == AccountStatus.APPROVED) {
            // 4a. APPROVATO
            String password = generatePassword();                        // in chiaro: solo per l'email
            account.setPasswordHash(passwordEncoder.encode(password));   // nel DB va SOLO l'hash
            account.setStatus(AccountStatus.APPROVED);
            accountRepository.save(account);                             // ha già un id → UPDATE

            // il Player nasce qui, collegato all'account appena approvato
            Player player = new Player();
            player.setAccount(account);
            playerRepository.save(player);                               // nessun id → INSERT

            emailService.sendApprovalEmail(account.getEmail(), account.getFirstName(), password);
        } else {
            // 4b. RIFIUTATO
            account.setStatus(AccountStatus.REJECTED);
            accountRepository.save(account);
            emailService.sendRejectionEmail(account.getEmail(), account.getFirstName());
        }

        // notifiche: approvata o rifiutata, si spegne per tutti gli admin
        notificationService.completeForAll(NotificationType.ACCOUNT_REGISTERED, id);

        return toDTO(account);
    }

    // Iniziali maiuscole, resto minuscolo. Gestisce anche i nomi composti:
    // static: la usa anche InvitationService
    static String capitalizeName(String name) {
        if (name == null) {
            return null;                              // il controllo dei campi obbligatori lo faremo con la validazione
        }
        String lower = name.trim().toLowerCase();     // toglie gli spazi ai lati e porta tutto in minuscolo
        StringBuilder result = new StringBuilder();
        boolean upperNext = true;                     // la prima lettera va sempre maiuscola

        for (char c : lower.toCharArray()) {          // scorre il nome lettera per lettera
            result.append(upperNext ? Character.toUpperCase(c) : c);
            // dopo uno spazio, un trattino o un apostrofo inizia una nuova parola → maiuscola
            upperNext = (c == ' ' || c == '-' || c == '\'');
        }
        return result.toString();
    }

    // genera una password casuale di PASSWORD_LENGTH caratteri presi da PASSWORD_CHARS
    private String generatePassword() {
        StringBuilder password = new StringBuilder();   // StringBuilder: per costruire una String pezzo per pezzo
        for (int i = 0; i < PASSWORD_LENGTH; i++) {
            int index = random.nextInt(PASSWORD_CHARS.length());   // posizione casuale da 0 a lunghezza-1
            password.append(PASSWORD_CHARS.charAt(index));
        }
        return password.toString();
    }

    // Account (Entity) → AccountDTO, in UN solo punto
    private AccountDTO toDTO(Account account) {
        return new AccountDTO(account.getId(), account.getFirstName(), account.getLastName(),
                account.getEmail(), account.getFitetCardNumber(), account.getStatus(),
                account.getCreatedAt(), account.getReviewedAt());
    }

    // stesso intervallo del refresh FITeT (FitetService.REFRESH_COOLDOWN_DAYS)
    private static final int CARD_CHANGE_COOLDOWN_DAYS = 9;

    // PATCH /api/accounts/me/fitet-card → il giocatore loggato modifica (o toglie) la SUA tessera
    public AccountDTO updateMyFitetCard(Long accountId, String fitetCardNumber) {

        // 1. 404 se l'account non esiste
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // 2. pulizia e controllo della tessera (vedi cleanFitetCard)
        String cleanCard = cleanFitetCard(fitetCardNumber);

        // 3. 409 se un ALTRO account ha già questa tessera (AndIdNot = "tutti tranne me")
        //    solo per le tessere vere: togliere la tessera (null) non può mai essere un conflitto
        if (cleanCard != null && accountRepository.existsByFitetCardNumberAndIdNot(cleanCard, accountId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "FITeT card already used by another account");
        }

        // 4. se la tessera è CAMBIATA (anche tolta), l'ID ATLETA salvato non è più valido:
        //    lo azzero, così il prossimo refresh rifà la ricerca con la tessera nuova.
        //    Objects.equals gestisce i null: null == null → true, null vs "1027354" → false (nessun errore)
        //    Se risalva la stessa tessera, non cambia niente e non si rifà la ricerca.
        if (!java.util.Objects.equals(account.getFitetCardNumber(), cleanCard)) {
            // 429 se la tessera attuale è GIÀ VERIFICATA (ha dati FITeT) ed è stata cambiata meno di 9 giorni fa.
            // Una tessera mai trovata (es. errore di battitura) si può correggere subito, senza limiti.
            java.time.LocalDateTime changedAt = account.getFitetCardChangedAt();
            if (account.getFitetAthleteId() != null && changedAt != null
                    && java.time.LocalDateTime.now().isBefore(changedAt.plusDays(CARD_CHANGE_COOLDOWN_DAYS))) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "FITeT card can be changed again on " + changedAt.plusDays(CARD_CHANGE_COOLDOWN_DAYS).toLocalDate());
            }
            account.setFitetAthleteId(null);
            account.setFitetCardChangedAt(java.time.LocalDateTime.now());
        }

        // 5. salvo la tessera nell'account (è l'Entity: il dato vero, nel DB)
        account.setFitetCardNumber(cleanCard);
        Account saved = accountRepository.save(account);

        // 6. rispondo con l'AccountDTO (toDTO: metodo privato di questo Service, riga 155)
        return toDTO(saved);
    }


    // Tessera FITeT pulita e controllata, usata sia all'iscrizione sia in updateMyFitetCard:
    //   null, vuota o solo spazi → null (nessuna tessera, MAI "": due "" sarebbero "uguali" per il 409)
    //   altrimenti tolgo gli spazi all'inizio e alla fine (" 1027354 " → "1027354")
    //   400 se non sono solo cifre: questo valore viene mandato al sito FITeT, quindi niente testo libero
    private String cleanFitetCard(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String card = raw.trim();
        if (!card.matches("\\d{1,10}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "FITeT card must contain only digits");
        }
        return card;
    }
}
