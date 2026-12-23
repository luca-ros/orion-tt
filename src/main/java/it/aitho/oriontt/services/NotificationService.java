package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.NotificationDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AccountRepository accountRepository;
    private final ClubMembershipRepository clubMembershipRepository;

    public NotificationService(NotificationRepository notificationRepository, AccountRepository accountRepository, ClubMembershipRepository clubMembershipRepository) {
        this.notificationRepository = notificationRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
    }

    // GET /api/notifications → ultime 10 dell'account, dalla più recente
    // nessuna notifica = lista vuota [], non è un errore 404
    public List<NotificationDTO> getMyNotifications(Long accountId) {
        List<NotificationDTO> result = new ArrayList<>();
        for (Notification n : notificationRepository.findTop10ByAccountIdOrderByCreatedAtDesc(accountId)) {
            result.add(toDTO(n));   // Entity → DTO
        }
        return result;
    }

    // segna come letta una notifica di chi chiama
    public NotificationDTO markAsRead(Long id, Long accountId) {

        // 404 se non esiste oppure se è di un altro account
        Notification notification = notificationRepository.findByIdAndAccountId(id, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));

        // se è già letta non cambia nulla: resta la data della prima lettura
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);   // ha già un id → UPDATE
        }
        return toDTO(notification);
    }

    // avvisa UN giocatore che deve confermare il risultato
    public void notifyMatchToConfirm(Player recipient, Match match) {

        // l'avversario è l'altro giocatore della partita
        boolean isPlayer1 = recipient.getId().equals(match.getPlayer1().getId());
        Player opponentPlayer = isPlayer1 ? match.getPlayer2() : match.getPlayer1();
        Account opponent = opponentPlayer.getAccount();   // nome e cognome stanno in Account

        String message = "Conferma il risultato della partita con "
                + opponent.getFirstName() + " " + opponent.getLastName();

        create(recipient.getAccount(), NotificationType.MATCH_TO_CONFIRM, message, match.getId());
    }

    // avvisa TUTTI gli admin dell'app: una riga per ogni admin
    public void notifyAccountRegistered(Account newAccount) {
        String message = "Nuova iscrizione da approvare: "
                + newAccount.getFirstName() + " " + newAccount.getLastName();

        for (Account admin : accountRepository.findByRole(AccountRole.ADMIN)) {
            // admin = chi riceve, newAccount = di chi si parla
            create(admin, NotificationType.ACCOUNT_REGISTERED, message, newAccount.getId());
        }
    }

    // avvisa gli admin di QUEL club: c'è una richiesta da approvare
    public void notifyClubJoinRequested(ClubMembership request) {
        Account applicant = request.getAccount();   // chi chiede di entrare
        Club club = request.getClub();

        String message = applicant.getFirstName() + " " + applicant.getLastName()
                + " chiede di entrare in " + club.getName();

        for (ClubMembership admin : clubMembershipRepository.findByClubIdAndRole(club.getId(), ClubRole.ADMIN)) {
            // reference_id = id della richiesta: è quello che serve per approvarla
            create(admin.getAccount(), NotificationType.CLUB_JOIN_REQUESTED, message, request.getId());
        }
    }

    // avvisa chi deve decidere su una partita contestata
    public void notifyMatchDisputed(Match match) {
        Account a1 = match.getPlayer1().getAccount();
        Account a2 = match.getPlayer2().getAccount();
        String message = "Partita contestata da decidere: "
                + a1.getFirstName() + " " + a1.getLastName() + " - "
                + a2.getFirstName() + " " + a2.getLastName();

        if (match.isEscalatedToAdmin()) {
            // decide l'admin → una riga per ogni admin dell'app
            for (Account admin : accountRepository.findByRole(AccountRole.ADMIN)) {
                create(admin, NotificationType.MATCH_DISPUTED, message, match.getId());
            }
        } else {
            // decide l'arbitro terzo = chi ha chiuso la partita
            create(match.getClosedBy().getAccount(), NotificationType.MATCH_DISPUTED, message, match.getId());
        }
    }

    // private: crea e salva una notifica, lo riuseremo per tutti gli eventi
    private void create(Account account, NotificationType type, String message, Long referenceId) {
        Notification notification = new Notification();
        notification.setAccount(account);
        notification.setType(type);
        notification.setMessage(message);
        notification.setReferenceId(referenceId);
        notification.setCreatedAt(LocalDateTime.now());
        // readAt resta null = non letta
        notificationRepository.save(notification);   // INSERT
    }

    // Entity → DTO: stesso ordine dei parametri del costruttore
    private NotificationDTO toDTO(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getMessage(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt());
    }
}