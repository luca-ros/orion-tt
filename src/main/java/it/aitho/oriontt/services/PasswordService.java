package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.LoginResponseDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.AccountTokenRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

// La password la sceglie l'utente da un link personale: stessa strada per iscrizione e recupero
@Service
public class PasswordService {

    private static final int LINK_HOURS = 24;
    private static final int RESEND_SECONDS = 60;   // al massimo un'email al minuto per account

    private final AccountRepository accountRepository;
    private final AccountTokenRepository accountTokenRepository;
    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;
    private final LinkTokenService linkTokenService;
    private final EmailService emailService;
    private final AuthService authService;
    private final NotificationService notificationService;

    public PasswordService(AccountRepository accountRepository, AccountTokenRepository accountTokenRepository,
                           PlayerRepository playerRepository, PasswordEncoder passwordEncoder,
                           LinkTokenService linkTokenService, EmailService emailService,
                           AuthService authService, NotificationService notificationService) {
        this.accountRepository = accountRepository;
        this.accountTokenRepository = accountTokenRepository;
        this.playerRepository = playerRepository;
        this.passwordEncoder = passwordEncoder;
        this.linkTokenService = linkTokenService;
        this.emailService = emailService;
        this.authService = authService;
        this.notificationService = notificationService;
    }

    // POST /api/auth/password-link → "password dimenticata" oppure "invia di nuovo il link"
    // non dice mai se l'email esiste: altrimenti chiunque scoprirebbe chi è iscritto
    @Transactional
    public void requestLink(String email) {
        Account account = accountRepository.findByEmail(email.trim().toLowerCase()).orElse(null);
        if (account == null || account.getStatus() == AccountStatus.REJECTED) {
            return;
        }
        LocalDateTime limit = LocalDateTime.now().minusSeconds(RESEND_SECONDS);
        if (accountTokenRepository.existsByAccountIdAndCreatedAtAfter(account.getId(), limit)) {
            return;   // appena mandato: niente email a raffica
        }
        sendLink(account);
    }

    // crea il link e lo manda; lo usa anche AccountService.register
    @Transactional
    public void sendLink(Account account) {
        String token = linkTokenService.newToken();

        AccountToken row = new AccountToken();
        row.setAccount(account);
        row.setTokenHash(linkTokenService.hash(token));
        row.setCreatedAt(LocalDateTime.now());
        row.setExpiresAt(LocalDateTime.now().plusHours(LINK_HOURS));
        accountTokenRepository.save(row);

        // se l'invio fallisce lancia un'eccezione → il DB torna com'era
        emailService.sendPasswordLinkEmail(account.getEmail(), account.getFirstName(), token);
    }

    // POST /api/auth/password → salva la password scelta e fa subito il login
    @Transactional
    public LoginResponseDTO setPassword(String token, String password) {

        // 400 se il link non esiste, è già stato usato o è scaduto (stesso messaggio per tutti)
        AccountToken row = accountTokenRepository.findByTokenHash(linkTokenService.hash(token))
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(LocalDateTime.now()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link not valid or expired"));

        Account account = row.getAccount();
        if (account.getStatus() == AccountStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account not approved");
        }

        activate(account, password);

        // spengo questo link e tutti gli altri ancora aperti dello stesso account
        for (AccountToken open : accountTokenRepository.findByAccountIdAndUsedAtIsNull(account.getId())) {
            open.setUsedAt(LocalDateTime.now());
            accountTokenRepository.save(open);
        }
        return authService.createSession(account);
    }

    // password scelta = email verificata → l'account è attivo, senza aspettare un admin
    // lo usa anche InvitationService quando l'invitato crea l'account
    @Transactional
    public void activate(Account account, String password) {

        // 400 se supera i 72 byte di BCrypt: @Size conta i caratteri, ma una lettera accentata vale 2 byte
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password too long");
        }

        account.setPasswordHash(passwordEncoder.encode(password));   // nel DB va SOLO l'hash
        if (account.getStatus() == AccountStatus.PENDING) {
            account.setStatus(AccountStatus.APPROVED);
            account.setReviewedAt(LocalDateTime.now());
        }
        accountRepository.save(account);

        // il Player nasce alla prima attivazione (nel recupero password c'è già)
        // l'admin dell'app può non essere un giocatore: a lui non lo creo
        if (account.getRole() == AccountRole.PLAYER && playerRepository.findByAccountId(account.getId()).isEmpty()) {
            Player player = new Player();
            player.setAccount(account);
            playerRepository.save(player);
        }

        // iscrizioni fatte prima di questa modifica: l'admin non deve più approvarle
        notificationService.completeForAll(NotificationType.ACCOUNT_REGISTERED, account.getId());
    }
}
