package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.ClubDTO;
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

    public ClubService(ClubRepository clubRepository, AccountRepository accountRepository, ClubMembershipRepository clubMembershipRepository) {
        this.clubRepository = clubRepository;
        this.accountRepository = accountRepository;
        this.clubMembershipRepository = clubMembershipRepository;
    }

    public List<ClubDTO> getClubs() {
        List<ClubDTO> result = new ArrayList<>();
        for (Club club : clubRepository.findAllByOrderByNameAsc()) {   // il metodo che hai scritto nel Repository
            result.add(toDTO(club));                  // Entity → DTO
        }
        return result;
    }

    // conversione in un solo punto, come in AccountService
    private ClubDTO toDTO(Club club) {
        return new ClubDTO(club.getId(), club.getName(), club.getCity(), club.getAddress());
    }

    // @Transactional: club e appartenenza si salvano insieme, oppure nessuno dei due
    @Transactional
    public ClubDTO createClub(Long accountId, CreateClubRequestDTO request) {

        // 1. 404 se l'account non esiste
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // 2. 409 se ha già un club o una richiesta in attesa
        if (clubMembershipRepository.findByAccountId(accountId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Account already has a club or a pending request");
        }

        // 3. crea il club
        Club club = new Club();
        club.setName(request.getName().trim());
        club.setCity(request.getCity().trim());
        club.setAddress(request.getAddress());
        clubRepository.save(club);          // INSERT: da qui club ha il suo id

        // 4. collega l'account al club appena creato
        ClubMembership membership = new ClubMembership();
        membership.setAccount(account);
        membership.setClub(club);
        membership.setRole(ClubRole.ADMIN);
        membership.setStatus(MembershipStatus.APPROVED);
        membership.setCreatedAt(LocalDateTime.now());
        clubMembershipRepository.save(membership);

        return toDTO(club);
    }
}