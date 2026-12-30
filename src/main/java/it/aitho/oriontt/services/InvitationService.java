package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.ClubInvitationDTO;
import it.aitho.oriontt.dto.InvitationPreviewDTO;
import it.aitho.oriontt.dto.InvitationRegisterRequestDTO;
import it.aitho.oriontt.dto.LoginResponseDTO;
import it.aitho.oriontt.dto.MyInvitationDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubInvitationRepository;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Inviti al club: l'admin invita un'email, chi apre il link entra senza altre conferme
@Service
public class InvitationService {

    private static final int INVITATION_DAYS = 7;
    private static final int RESEND_SECONDS = 60;
    private static final int MAX_OPEN_INVITATIONS = 30;   // per club: evita che l'app diventi un modo per mandare spam

    private final ClubInvitationRepository invitationRepository;
    private final ClubMembershipRepository clubMembershipRepository;
    private final AccountRepository accountRepository;
    private final ClubAccessService clubAccessService;
    private final LinkTokenService linkTokenService;
    private final EmailService emailService;
    private final PasswordService passwordService;
    private final AuthService authService;
    private final NotificationService notificationService;

    public InvitationService(ClubInvitationRepository invitationRepository,
                             ClubMembershipRepository clubMembershipRepository,
                             AccountRepository accountRepository, ClubAccessService clubAccessService,
                             LinkTokenService linkTokenService, EmailService emailService,
                             PasswordService passwordService, AuthService authService,
                             NotificationService notificationService) {
        this.invitationRepository = invitationRepository;
        this.clubMembershipRepository = clubMembershipRepository;
        this.accountRepository = accountRepository;
        this.clubAccessService = clubAccessService;
        this.linkTokenService = linkTokenService;
        this.emailService = emailService;
        this.passwordService = passwordService;
        this.authService = authService;
        this.notificationService = notificationService;
    }

    // ===== lato admin del club =====

    // POST /api/clubs/me/invitations
    @Transactional
    public ClubInvitationDTO send(Long accountId, String rawEmail) {
        ClubMembership admin = clubAccessService.requireClubAdmin(accountId);   // 403
        Club club = admin.getClub();
        String email = rawEmail.trim().toLowerCase();

        // 409 se è già nel club
        Account existing = accountRepository.findByEmail(email).orElse(null);
        if (existing != null && isMemberOf(existing, club)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Player already in this club");
        }

        // invito già aperto per la stessa email: il nuovo prende il suo posto
        LocalDateTime now = LocalDateTime.now();
        for (ClubInvitation old : invitationRepository.findByClubIdAndEmailAndAcceptedAtIsNull(club.getId(), email)) {
            if (old.getCreatedAt().isAfter(now.minusSeconds(RESEND_SECONDS))) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Invitation just sent");
            }
            invitationRepository.delete(old);
        }

        // solo quelli non scaduti occupano un posto
        long open = invitationRepository.findByClubIdAndAcceptedAtIsNullOrderByCreatedAtDesc(club.getId()).stream()
                .filter(i -> i.getExpiresAt().isAfter(now))
                .count();
        if (open >= MAX_OPEN_INVITATIONS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Too many open invitations");
        }

        String token = linkTokenService.newToken();
        ClubInvitation invitation = new ClubInvitation();
        invitation.setClub(club);
        invitation.setInvitedBy(admin.getAccount());
        invitation.setEmail(email);
        invitation.setTokenHash(linkTokenService.hash(token));
        invitation.setCreatedAt(now);
        invitation.setExpiresAt(now.plusDays(INVITATION_DAYS));
        invitationRepository.save(invitation);

        emailService.sendClubInvitationEmail(email, fullName(admin.getAccount()), club.getName(), token);
        return toDTO(invitation);
    }

    // GET /api/clubs/me/invitations → non ancora accettati
    public List<ClubInvitationDTO> getMine(Long accountId) {
        Long clubId = clubAccessService.requireClubAdmin(accountId).getClub().getId();
        List<ClubInvitationDTO> result = new ArrayList<>();
        for (ClubInvitation i : invitationRepository.findByClubIdAndAcceptedAtIsNullOrderByCreatedAtDesc(clubId)) {
            result.add(toDTO(i));
        }
        return result;
    }

    // DELETE /api/clubs/me/invitations/{id} → il link smette di funzionare
    @Transactional
    public void cancel(Long accountId, Long invitationId) {
        Long clubId = clubAccessService.requireClubAdmin(accountId).getClub().getId();
        ClubInvitation invitation = invitationRepository.findByIdAndClubIdAndAcceptedAtIsNull(invitationId, clubId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found"));
        invitationRepository.delete(invitation);
    }

    // ===== lato invitato =====

    // GET /api/invitations/{token} → pubblico: chi ha il link vede chi lo invita e dove
    public InvitationPreviewDTO preview(String token) {
        ClubInvitation invitation = findValid(token);
        return new InvitationPreviewDTO(invitation.getClub().getName(), invitation.getClub().getCity(),
                fullName(invitation.getInvitedBy()), invitation.getEmail(),
                hasActiveAccount(accountRepository.findByEmail(invitation.getEmail()).orElse(null)));
    }

    // POST /api/invitations/{token}/accept → ha già un account ed è loggato
    @Transactional
    public void accept(String token, Long accountId) {
        ClubInvitation invitation = findValid(token);
        Account account = findAccount(accountId);

        // 403 se il link è stato inoltrato a qualcun altro
        if (!account.getEmail().equalsIgnoreCase(invitation.getEmail())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invitation for another email");
        }
        join(account, invitation);
    }

    // GET /api/invitations → gli inviti ancora validi per l'email dell'utente loggato
    // l'email è sua di sicuro: per attivare l'account ha aperto un link arrivato lì
    public List<MyInvitationDTO> getReceived(Long accountId) {
        String email = findAccount(accountId).getEmail().toLowerCase();   // negli inviti è salvata in minuscolo
        List<MyInvitationDTO> result = new ArrayList<>();
        for (ClubInvitation i : invitationRepository
                .findByEmailAndAcceptedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(email, LocalDateTime.now())) {
            result.add(new MyInvitationDTO(i.getId(), i.getClub().getName(), i.getClub().getCity(),
                    fullName(i.getInvitedBy())));
        }
        return result;
    }

    // POST /api/invitations/received/{id}/accept → entra nel club senza passare dal link
    @Transactional
    public void acceptReceived(Long accountId, Long invitationId) {
        Account account = findAccount(accountId);

        // 404 anche se l'invito è di un'altra persona: l'id si può indovinare, non deve dire se esiste
        ClubInvitation invitation = invitationRepository.findById(invitationId)
                .filter(i -> i.getEmail().equalsIgnoreCase(account.getEmail()))
                .filter(this::isOpen)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not valid or expired"));
        join(account, invitation);
    }

    // POST /api/invitations/{token}/register → pubblico: crea l'account, entra nel club e fa il login
    // l'email non va verificata: chi ha aperto il link l'ha ricevuto lì
    @Transactional
    public LoginResponseDTO register(String token, InvitationRegisterRequestDTO request) {
        ClubInvitation invitation = findValid(token);
        Account account = accountRepository.findByEmail(invitation.getEmail()).orElse(null);

        // 409: ha già un account attivo, deve accedere (altrimenti il link cambierebbe la sua password)
        if (hasActiveAccount(account)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already exists");
        }
        if (account != null && account.getStatus() == AccountStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account not approved");
        }
        if (account == null) {
            account = new Account();
            account.setEmail(invitation.getEmail());
            account.setRole(AccountRole.PLAYER);
            account.setStatus(AccountStatus.PENDING);   // activate lo porta ad APPROVED
            account.setCreatedAt(LocalDateTime.now());
        }
        // vale anche per chi si era iscritto senza mai scegliere la password
        account.setFirstName(AccountService.capitalizeName(request.getFirstName()));
        account.setLastName(AccountService.capitalizeName(request.getLastName()));
        accountRepository.save(account);

        passwordService.activate(account, request.getPassword());
        join(account, invitation);
        return authService.createSession(account);
    }

    // ===== metodi di supporto =====

    // 404 se il link non esiste, è già stato usato, annullato o scaduto (stesso messaggio per tutti)
    private ClubInvitation findValid(String token) {
        return invitationRepository.findByTokenHash(linkTokenService.hash(token))
                .filter(this::isOpen)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not valid or expired"));
    }

    // non ancora usato e non scaduto
    private boolean isOpen(ClubInvitation invitation) {
        return invitation.getAcceptedAt() == null && invitation.getExpiresAt().isAfter(LocalDateTime.now());
    }

    private Account findAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private void join(Account account, ClubInvitation invitation) {
        ClubMembership membership = clubMembershipRepository.findByAccountId(account.getId()).orElse(null);

        if (membership != null && membership.getStatus() == MembershipStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already has a club");
        }
        if (membership == null) {
            membership = new ClubMembership();
            membership.setAccount(account);
            membership.setCreatedAt(LocalDateTime.now());
        } else {
            // aveva una richiesta in attesa (qui o in un altro club): l'invito la sostituisce
            notificationService.completeForAll(NotificationType.CLUB_JOIN_REQUESTED, membership.getId());
        }
        membership.setClub(invitation.getClub());
        membership.setRole(ClubRole.MEMBER);
        membership.setStatus(MembershipStatus.APPROVED);   // l'invito vale già come approvazione
        clubMembershipRepository.save(membership);

        invitation.setAcceptedAt(LocalDateTime.now());
        invitationRepository.save(invitation);
    }

    private boolean isMemberOf(Account account, Club club) {
        return clubMembershipRepository.findByAccountId(account.getId())
                .filter(m -> m.getStatus() == MembershipStatus.APPROVED && m.getClub().getId().equals(club.getId()))
                .isPresent();
    }

    // attivo = ha già scelto una password
    private boolean hasActiveAccount(Account account) {
        return account != null && account.getPasswordHash() != null;
    }

    private String fullName(Account account) {
        return account.getFirstName() + " " + account.getLastName();
    }

    private ClubInvitationDTO toDTO(ClubInvitation i) {
        return new ClubInvitationDTO(i.getId(), i.getEmail(), i.getCreatedAt(), i.getExpiresAt());
    }
}
