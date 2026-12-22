package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.ClubDTO;
import it.aitho.oriontt.dto.ClubMembershipDTO;
import it.aitho.oriontt.dto.CreateClubRequestDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.ClubRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class ClubService {

    private final ClubRepository clubRepository;
    private final AccountRepository accountRepository;
    private final ClubMembershipRepository clubMembershipRepository;

    public ClubService(ClubRepository clubRepository, AccountRepository accountRepository,
                       ClubMembershipRepository clubMembershipRepository) {
        this.clubRepository = clubRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
    }

    // GET /api/clubs → elenco dei club in ordine alfabetico
    public List<ClubDTO> getClubs() {
        List<ClubDTO> result = new ArrayList<>();
        for (Club club : clubRepository.findAllByOrderByNameAsc()) {
            result.add(toDTO(club));   // Entity → DTO
        }
        return result;
    }

    // POST /api/clubs → crea un club, chi lo crea ne diventa admin
    // @Transactional: club e appartenenza si salvano insieme, oppure nessuno dei due
    @Transactional
    public ClubDTO createClub(Long accountId, CreateClubRequestDTO request) {
        Account account = getAccountWithoutClub(accountId);   // 404 o 409

        Club club = new Club();
        club.setName(request.getName().trim());
        club.setCity(request.getCity().trim());
        club.setAddress(request.getAddress());
        clubRepository.save(club);   // INSERT: da qui club ha il suo id

        // chi crea il club lo gestisce ed è dentro subito
        saveMembership(account, club, ClubRole.ADMIN, MembershipStatus.APPROVED);
        return toDTO(club);
    }

    // POST /api/clubs/{id}/memberships → chiede di entrare: decide l'admin del club
    public ClubMembershipDTO requestMembership(Long clubId, Long accountId) {
        Club club = clubRepository.findById(clubId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Club not found"));
        Account account = getAccountWithoutClub(accountId);   // 404 o 409

        // chi chiede è un semplice membro, in attesa di approvazione
        ClubMembership membership = saveMembership(account, club, ClubRole.MEMBER, MembershipStatus.PENDING);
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

    // Entity → DTO
    private ClubDTO toDTO(Club club) {
        return new ClubDTO(club.getId(), club.getName(), club.getCity(), club.getAddress());
    }

    private ClubMembershipDTO toMembershipDTO(ClubMembership membership) {
        return new ClubMembershipDTO(membership.getId(), membership.getClub().getId(),
                membership.getClub().getName(), membership.getRole(), membership.getStatus());
    }
}