package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.ClubDTO;
import it.aitho.oriontt.entities.Club;
import it.aitho.oriontt.repositories.ClubRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ClubService {

    private final ClubRepository clubRepository;

    public ClubService(ClubRepository clubRepository) {
        this.clubRepository = clubRepository;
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
}