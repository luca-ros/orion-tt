package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import it.aitho.oriontt.services.FitetService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fitet")
public class FitetController {

    private final FitetService fitetService;

    public FitetController(FitetService fitetService) {
        this.fitetService = fitetService;
    }

    // GET /api/fitet/me → classifica FITeT del giocatore loggato, letta SOLO dal DB
    @GetMapping("/me")
    public FitetRankingResponseDTO getMyRanking(@AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject()); // id dell'account preso dal token, mai dall'URL
        return fitetService.getMyRanking(accountId);
    }

    // POST /api/fitet/me/refresh → va alla FITeT, aggiorna e salva la classifica del giocatore loggato
    // POST perché modifica dati sul server (crea o aggiorna la riga in fitet_rankings)
    @PostMapping("/me/refresh")
    public FitetRankingResponseDTO refreshMyRanking(@AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return fitetService.refreshMyRanking(accountId);
    }
}