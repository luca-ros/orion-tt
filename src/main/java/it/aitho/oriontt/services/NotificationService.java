package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.NotificationDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.NotificationRepository;
import org.springframework.context.ApplicationEventPublisher;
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
    private final ApplicationEventPublisher events;   // annuncia un evento: PushService lo ascolta e scrive ai telefoni

    public NotificationService(NotificationRepository notificationRepository,
                               AccountRepository accountRepository,
                               ClubMembershipRepository clubMembershipRepository,
                               ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
        this.events = events;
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

        String opponent = opponentName(recipient, match);
        create(recipient.getAccount(), NotificationType.MATCH_TO_CONFIRM,
                "Conferma il risultato della partita con " + opponent, match.getId());

        // sul telefono c'è anche il risultato: chi non ha mai giocato se ne accorge subito
        boolean isPlayer1 = recipient.getId().equals(match.getPlayer1().getId());
        int mine = isPlayer1 ? match.countSetsWonByPlayer1() : match.countSetsWonByPlayer2();
        int theirs = isPlayer1 ? match.countSetsWonByPlayer2() : match.countSetsWonByPlayer1();
        push(recipient.getAccount(), "Risultato da confermare",
                "Partita con " + opponent + ": hai " + (mine > theirs ? "vinto " : "perso ")
                        + mine + "–" + theirs + ". È giusto?", matchPath(match), confirmTag(match));
    }

    // promemoria prima della conferma automatica: SOLO sul telefono, nella campanella c'è già la notifica
    public void remindMatchToConfirm(Player recipient, Match match, long hoursLeft) {
        push(recipient.getAccount(), "Manca la tua conferma",
                "Tra circa " + (hoursLeft == 1 ? "un'ora" : hoursLeft + " ore") + " il risultato con "
                        + opponentName(recipient, match) + " diventa definitivo.",
                matchPath(match), confirmTag(match));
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
            push(admin.getAccount(), "Richiesta per il tuo club", message, "/?notifications", "join-" + request.getId());
        }
    }

    // avvisa chi aveva chiesto di entrare: l'admin ha approvato
    // solo informativa: si spegne quando la apre (markAsRead)
    public void notifyClubJoinApproved(ClubMembership membership) {
        Club club = membership.getClub();
        create(membership.getAccount(), NotificationType.CLUB_JOIN_APPROVED,
                "Ora fai parte di " + club.getName(), club.getId());
        push(membership.getAccount(), "Sei nel club", "Ora fai parte di " + club.getName() + ".", "/?club", "club-answer");
    }

    // avvisa chi aveva chiesto di entrare: l'admin ha rifiutato (solo informativa)
    public void notifyClubJoinRejected(Account applicant, Club club) {
        create(applicant, NotificationType.CLUB_JOIN_REJECTED,
                club.getName() + " non ha accettato la tua richiesta", club.getId());
        push(applicant, "Richiesta non accettata",
                club.getName() + " non ha accettato la tua richiesta.", "/?club", "club-answer");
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
                pushDisputed(admin, a1, a2, match);
            }
        } else {
            // decide l'arbitro terzo = chi ha chiuso la partita
            create(match.getClosedBy().getAccount(), NotificationType.MATCH_DISPUTED, message, match.getId());
            pushDisputed(match.getClosedBy().getAccount(), a1, a2, match);
        }
    }

    private void pushDisputed(Account recipient, Account a1, Account a2, Match match) {
        push(recipient, "Partita contestata", a1.getLastName() + " – " + a2.getLastName()
                + ": devi decidere tu il risultato.", matchPath(match), "dispute-" + match.getId());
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

    // annuncia l'avviso per i telefoni: parte solo se il salvataggio nel DB riesce (vedi PushService)
    private void push(Account account, String title, String body, String path, String tag) {
        events.publishEvent(new PushEvent(account.getId(), title, body, path, tag));
    }

    // nome e cognome dell'altro giocatore della partita (stanno in Account)
    private String opponentName(Player recipient, Match match) {
        boolean isPlayer1 = recipient.getId().equals(match.getPlayer1().getId());
        Account opponent = (isPlayer1 ? match.getPlayer2() : match.getPlayer1()).getAccount();
        return opponent.getFirstName() + " " + opponent.getLastName();
    }

    private String matchPath(Match match) {
        return "/?match=" + match.getId();
    }

    // stesso tag per richiesta e promemoria: sul telefono ne resta una sola
    private String confirmTag(Match match) {
        return "confirm-" + match.getId();
    }

    // Entity → DTO: stesso ordine dei parametri del costruttore
    private NotificationDTO toDTO(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getMessage(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt());
    }
}