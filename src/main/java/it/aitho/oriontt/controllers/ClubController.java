package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.ClubDTO;
import it.aitho.oriontt.services.ClubService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/clubs")
public class ClubController {

    private final ClubService clubService;

    // constructor injection: il Service lo passa Spring
    public ClubController(ClubService clubService) {
        this.clubService = clubService;
    }

    // GET /api/clubs → elenco dei club, in ordine alfabetico
    @GetMapping
    public List<ClubDTO> getClubs() {
        return clubService.getClubs();   // nessuna logica qui: passa tutto al Service
    }
}
