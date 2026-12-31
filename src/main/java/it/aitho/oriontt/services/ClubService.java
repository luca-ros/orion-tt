package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.*;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubInvitationRepository;
import it.aitho.oriontt.repositories.ClubMemberCount;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.ClubRepository;
import it.aitho.oriontt.repositories.MatchRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ClubService {

    private final ClubRepository clubRepository;
    private final AccountRepository accountRepository;
    private final ClubMembershipRepository clubMembershipRepository;
    private final NotificationService notificationService;
    private final ClubAccessService clubAccessService;
    private final ClubInvitationRepository clubInvitationRepository;
    private final MatchRepository matchRepository;

    public ClubService(ClubRepository clubRepository, AccountRepository accountRepository,
                       ClubMembershipRepository clubMembershipRepository, NotificationService notificationService,
                       ClubAccessService clubAccessService,
                       ClubInvitationRepository clubInvitationRepository,
                       MatchRepository matchRepository) {
        this.clubRepository = clubRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
        this.notificationService = notificationService;
        this.clubAccessService = clubAccessService;
        this.clubInvitationRepository = clubInvitationRepository;
        this.matchRepository = matchRepository;
    }

    // GET /api/clubs → elenco dei club in ordine alfabetico, ognuno col numero dei membri
    public List<ClubListItemDTO> getClubs() {
        // 2 query in tutto: una per i conteggi, una per i club
        Map<Long, Long> membersByClub = new HashMap<>();   // id del club → quanti membri
        for (ClubMemberCount count : clubMembershipRepository.countMembersByClub(MembershipStatus.APPROVED)) {
            membersByClub.put(count.getClubId(), count.getMembers());
        }

        List<ClubListItemDTO> result = new ArrayList<>();
        for (Club club : clubRepository.findAllByOrderByNameAsc()) {
            result.add(new ClubListItemDTO(club.getId(), club.getName(), club.getCity(), club.getAddress(),
                    membersByClub.getOrDefault(club.getId(), 0L)));   // nessuna riga = 0 membri
        }
        return result;
    }

    // GET /api/clubs/me → il mio club o la mia richiesta in attesa; null se non ho nessuno dei due
    public MyClubDTO getMyClub(Long accountId) {
        return clubMembershipRepository.findByAccountId(accountId)
                .map(m -> new MyClubDTO(m.getId(), toDTO(m.getClub()), m.getRole(), m.getStatus()))
                .orElse(null);
    }

    // GET /api/clubs/me/members → i compagni di club, senza email: lo vede ogni membro
    public List<ClubMateDTO> getMyClubMates(Long accountId) {
        Long clubId = clubAccessService.requireMember(accountId).getClub().getId();   // 403 se non ha un club
        List<ClubMateDTO> result = new ArrayList<>();
        for (ClubMembership m : clubMembershipRepository.findByClubIdAndStatus(clubId, MembershipStatus.APPROVED)) {
            Account a = m.getAccount();
            result.add(new ClubMateDTO(m.getId(), a.getId(), a.getFirstName(), a.getLastName(), m.getRole()));
        }
        return result;
    }

    // POST /api/clubs → crea un club, chi lo crea ne diventa admin
    // @Transactional: club e appartenenza si salvano insieme, oppure nessuno dei due
    @Transactional
    public ClubDTO createClub(Long accountId, CreateClubRequestDTO request) {
        Account account = getAccountWithoutClub(accountId);   // 404 o 409

        // 409 se c'è già: chi gioca lì deve chiedere di entrare, non aprirne un doppione
        // "A.S.D. Pongistica-Messina" = "Pongistica Messina", ma "Pongistica Messina Special" è un altro club
        String nameKey = ClubName.key(request.getName(), request.getCity());
        if (clubRepository.existsByNameKey(nameKey)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Club already exists");
        }

        Club club = saveClub(new Club(), request, nameKey);   // INSERT: da qui club ha il suo id

        // chi crea il club lo gestisce ed è dentro subito
        saveMembership(account, club, ClubRole.ADMIN, MembershipStatus.APPROVED);
        return toDTO(club);
    }

    // PUT /api/clubs/me → l'admin corregge nome, città e indirizzo del SUO club
    @Transactional
    public ClubDTO updateMyClub(Long accountId, CreateClubRequestDTO request) {
        Club club = clubAccessService.requireClubAdmin(accountId).getClub();   // 403 se non è admin

        // stesso controllo della creazione, ma solo se il nome pulito cambia: altrimenti troverebbe sé stesso
        String nameKey = ClubName.key(request.getName(), request.getCity());
        if (!nameKey.equals(club.getNameKey()) && clubRepository.existsByNameKey(nameKey)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Club already exists");
        }
        return toDTO(saveClub(club, request, nameKey));   // ha già un id → UPDATE
    }

    // POST /api/clubs/{id}/memberships → chiede di entrare: decide l'admin del club
    // @Transactional: richiesta e notifica si salvano insieme, oppure nessuna delle due
    @Transactional
    public ClubMembershipDTO requestMembership(Long clubId, Long accountId) {
        Club club = clubRepository.findById(clubId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
        Account account = getAccountWithoutClub(accountId);   // 404 o 409

        // chi chiede è un semplice membro, in attesa di approvazione
        ClubMembership membership = saveMembership(account, club, ClubRole.MEMBER, MembershipStatus.PENDING);

        // dopo il save: alla notifica serve l'id della richiesta
        notificationService.notifyClubJoinRequested(membership);

        return toMembershipDTO(membership);
    }

    // approva una richiesta: può farlo solo l'admin di QUEL club
    @Transactional
    public ClubMembershipDTO approveMembership(Long membershipId, Long accountId) {

        // 1. 404 se la richiesta non esiste
        ClubMembership membership = clubMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membership not found"));

        // 2. chi approva deve essere admin dello stesso club della richiesta
        checkClubAdmin(accountId, membership.getClub().getId());

        // 3. si approva solo una richiesta in attesa
        if (membership.getStatus() != MembershipStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Membership already approved");
        }

        membership.setStatus(MembershipStatus.APPROVED);   // cambia solo lo status, il ruolo resta MEMBER
        clubMembershipRepository.save(membership);         // ha già un id → UPDATE

        // notifiche: richiesta approvata, si spegne per tutti gli admin del club e si avvisa il giocatore
        notificationService.completeForAll(NotificationType.CLUB_JOIN_REQUESTED, membershipId);
        notificationService.notifyClubJoinApproved(membership);

        return toMembershipDTO(membership);
    }

    // richieste o membri del club di chi chiama: solo per l'admin
    public List<ClubMemberDTO> getMyClubMemberships(Long accountId, MembershipStatus status) {

        // 1. il club si ricava dall'account loggato, mai da un valore mandato dal frontend
        ClubMembership mine = clubMembershipRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the club admin can do this"));
        Long clubId = mine.getClub().getId();
        checkClubAdmin(accountId, clubId);   // 403 se non è admin

        // 2. solo le righe di QUEL club
        List<ClubMemberDTO> result = new ArrayList<>();
        for (ClubMembership m : clubMembershipRepository.findByClubIdAndStatus(clubId, status)) {
            Account a = m.getAccount();
            result.add(new ClubMemberDTO(m.getId(), a.getFirstName(), a.getLastName(), a.getEmail(),
                    m.getRole(), m.getStatus(), m.getCreatedAt()));
        }
        return result;
    }

    // DELETE /api/clubs/memberships/{id} → l'admin rifiuta una richiesta in attesa
    @Transactional
    public void rejectMembership(Long membershipId, Long accountId) {

        // 404 se la richiesta non esiste
        ClubMembership membership = clubMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membership not found"));

        // 403 se chi chiama non è l'admin di quel club
        checkClubAdmin(accountId, membership.getClub().getId());

        // 409 se è già un membro approvato: non si toglie da qui
        if (membership.getStatus() != MembershipStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Membership already approved");
        }

        clubMembershipRepository.delete(membership);

        // notifiche: richiesta rifiutata
        notificationService.completeForAll(NotificationType.CLUB_JOIN_REQUESTED, membershipId);
        notificationService.notifyClubJoinRejected(membership.getAccount(), membership.getClub());
    }

    // DELETE /api/clubs/me/membership → il giocatore esce, o annulla la sua richiesta
    @Transactional
    public void leaveClub(Long accountId) {

        // 404 se non ha nessun club
        ClubMembership mine = clubMembershipRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account has no club"));

        // sono l'unico membro: uscendo il club si chiude (es. creato per sbaglio)
        if (isOnlyMember(mine)) {
            closeClub(mine);
            return;
        }

        // un admin può uscire solo se ne resta almeno un altro
        if (mine.getRole() == ClubRole.ADMIN) {
            checkNotLastAdmin(mine.getClub().getId());
        }

        clubMembershipRepository.delete(mine);

        // notifiche: se era ancora una richiesta in attesa, l'ha ritirata lui
        notificationService.completeForAll(NotificationType.CLUB_JOIN_REQUESTED, mine.getId());
    }

    // nomina un admin, oppure lo riporta a semplice membro
    public ClubMembershipDTO updateRole(Long membershipId, ClubRole newRole, Long accountId) {

        ClubMembership membership = clubMembershipRepository.findById(membershipId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Membership not found"));
        Long clubId = membership.getClub().getId();
        checkClubAdmin(accountId, clubId);   // 403 se non è admin di quel club

        // chi è in attesa non è ancora nel club
        if (membership.getStatus() != MembershipStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Membership not approved yet");
        }

        // togliere il ruolo a un admin: solo se ne resta almeno un altro
        if (membership.getRole() == ClubRole.ADMIN && newRole == ClubRole.MEMBER) {
            checkNotLastAdmin(clubId);
        }

        membership.setRole(newRole);
        clubMembershipRepository.save(membership);
        return toMembershipDTO(membership);
    }

    // ===== metodi di supporto =====

    // restituisce l'account solo se esiste (404) e non ha già un club o una richiesta (409)
    private Account getAccountWithoutClub(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        if (clubMembershipRepository.findByAccountId(accountId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already has a club or a pending request");
        }
        return account;
    }

    // passa solo se l'account è admin approvato del club indicato
    private void checkClubAdmin(Long accountId, Long clubId) {
        ClubMembership mine = clubMembershipRepository.findByAccountId(accountId).orElse(null);
        boolean isAdmin = mine != null
                && mine.getRole() == ClubRole.ADMIN
                && mine.getStatus() == MembershipStatus.APPROVED
                && mine.getClub().getId().equals(clubId);   // Long: si confronta con equals, non con ==
        if (!isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the club admin can do this");
        }
    }

    // copia i dati della richiesta nel club e lo salva: lo usano creazione e modifica
    private Club saveClub(Club club, CreateClubRequestDTO request, String nameKey) {
        club.setName(request.getName().trim());
        club.setCity(request.getCity().trim());
        club.setAddress(request.getAddress());
        club.setNameKey(nameKey);
        try {
            return clubRepository.saveAndFlush(club);   // scrive subito, così un doppione si scopre qui
        } catch (DataIntegrityViolationException e) {
            // due richieste uguali nello stesso istante: la seconda la ferma il vincolo UNIQUE
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Club already exists");
        }
    }

    // crea e salva l'appartenenza: ruolo e stato li decide chi chiama il metodo
    private ClubMembership saveMembership(Account account, Club club, ClubRole role, MembershipStatus status) {
        ClubMembership membership = new ClubMembership();
        membership.setAccount(account);
        membership.setClub(club);
        membership.setRole(role);
        membership.setStatus(status);
        membership.setCreatedAt(LocalDateTime.now());
        return clubMembershipRepository.save(membership);
    }

    // true se sono dentro (APPROVED) e non c'è nessun altro membro
    // chi è PENDING non è nel club: la sua uscita annulla solo la richiesta
    private boolean isOnlyMember(ClubMembership mine) {
        return mine.getStatus() == MembershipStatus.APPROVED
                && clubMembershipRepository.countByClubIdAndStatus(mine.getClub().getId(), MembershipStatus.APPROVED) == 1;
    }

    // chiude il club: prima le righe che lo usano come foreign key, poi il club
    private void closeClub(ClubMembership mine) {
        Club club = mine.getClub();

        // chi aspettava una risposta torna libero e viene avvisato
        for (ClubMembership request : clubMembershipRepository.findByClubIdAndStatus(club.getId(), MembershipStatus.PENDING)) {
            notificationService.completeForAll(NotificationType.CLUB_JOIN_REQUESTED, request.getId());
            notificationService.notifyClubJoinRejected(request.getAccount(), club);
            clubMembershipRepository.delete(request);
        }

        clubInvitationRepository.deleteByClubId(club.getId());   // i link già mandati smettono di funzionare
        matchRepository.detachClub(club.getId());                // le partite giocate restano ai giocatori
        clubMembershipRepository.delete(mine);
        clubRepository.delete(club);
    }

    // 409 se il club ha un solo admin
    private void checkNotLastAdmin(Long clubId) {
        if (clubMembershipRepository.countByClubIdAndRole(clubId, ClubRole.ADMIN) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The club must have at least one admin");
        }
    }

    // Entity → DTO
    private ClubDTO toDTO(Club club) {
        return new ClubDTO(club.getId(), club.getName(), club.getCity(), club.getAddress());
    }

    private ClubMembershipDTO toMembershipDTO(ClubMembership membership) {
        return new ClubMembershipDTO(membership.getId(), membership.getClub().getId(),
                membership.getClub().getName(), membership.getRole(), membership.getStatus());
    }
}