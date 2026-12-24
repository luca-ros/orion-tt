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

    public NotificationService(NotificationRepository notificationRepository,
                               AccountRepository accountRepository,
                               ClubMembershipRepository clubMembershipRepository) {
        this.notificationRepository = notificationRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
    }

    // ===== lettura =====

    // GET /api/notifications → prima quelle da fare (tutte), poi le ultime 10 già fatte
    // nessuna notifica = lista vuota [], non è un errore 404
    public List<NotificationDTO> getMyNotifications(Long accountId) {
        List<NotificationDTO> result = new ArrayList<>();
        for (Notification n : notificationRepository.findByAccountIdAndReadAtIsNullOrderByCreatedAtDesc(accountId)) {
            result.add(toDTO(n));   // Entity → DTO
        }
        for (Notification n : notificationRepository.findTop10ByAccountIdAndReadAtIsNotNullOrderByReadAtDesc(accountId)) {
            result.add(toDTO(n));
        }
        return result;
    }

    // PATCH /api/notifications/{id}/read → per le future notifiche solo informative
    // quelle con un'azione si spengono da sole con completeForAll / completeForAccount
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

    // ===== eventi: creano le notifiche =====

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

    // avvisa chi aveva chiesto di entrare: l'admin ha approvato
    // solo informativa: si spegne quando la apre (markAsRead)
    public void notifyClubJoinApproved(ClubMembership membership) {
        Club club = membership.getClub();
        create(membership.getAccount(), NotificationType.CLUB_JOIN_APPROVED,
                "Ora fai parte di " + club.getName(), club.getId());
    }

    // avvisa chi aveva chiesto di entrare: l'admin ha rifiutato (solo informativa)
    public void notifyClubJoinRejected(Account applicant, Club club) {
        create(applicant, NotificationType.CLUB_JOIN_REJECTED,
                club.getName() + " non ha accettato la tua richiesta", club.getId());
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

    // ===== azione fatta: spengono le notifiche =====

    // la cosa è fatta: si spegne per TUTTI quelli che erano stati avvisati
    public void completeForAll(NotificationType type, Long referenceId) {
        complete(notificationRepository.findByTypeAndReferenceIdAndReadAtIsNull(type, referenceId));
    }

    // si spegne solo per UN account (es. ha confermato lui, l'avversario deve ancora farlo)
    public void completeForAccount(Long accountId, NotificationType type, Long referenceId) {
        complete(notificationRepository.findByAccountIdAndTypeAndReferenceIdAndReadAtIsNull(accountId, type, referenceId));
    }

    // ===== metodi di supporto =====

    // read_at con la data = fatta
    private void complete(List<Notification> notifications) {
        for (Notification n : notifications) {
            n.setReadAt(LocalDateTime.now());
        }
        notificationRepository.saveAll(notifications);   // UPDATE (lista vuota = non fa niente)
    }

    // crea e salva una notifica: la usano tutti gli eventi
    private void create(Account account, NotificationType type, String message, Long referenceId) {
        Notification notification = new Notification();
        notification.setAccount(account);
        notification.setType(type);
        // la colonna ha 255 caratteri: con nomi lunghissimi il testo si accorcia, invece di far fallire la partita
        notification.setMessage(message.length() > 255 ? message.substring(0, 252) + "..." : message);
        notification.setReferenceId(referenceId);
        notification.setCreatedAt(LocalDateTime.now());
        // readAt resta null = ancora da fare
        notificationRepository.save(notification);   // INSERT
    }

    // Entity → DTO: stesso ordine dei parametri del costruttore
    private NotificationDTO toDTO(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getMessage(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt());
    }
}