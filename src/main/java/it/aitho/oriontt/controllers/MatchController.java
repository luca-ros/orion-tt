package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.*;
import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.services.MatchService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;   // ← serve per List<MatchDTO>

@RestController
@RequestMapping("/api/matches")   // tutti gli indirizzi di questa classe iniziano così
public class MatchController {

    // il Service controlla l'id e recupera la partita
    private final MatchService matchService;

    // costruttore: Spring passa qui il MatchService da solo (Dependency Injection)
    public MatchController(MatchService matchService) {
        this.matchService = matchService;
    }

    // Il Service lavora con le Entity (Match); il Controller, prima di rispondere,
    // le converte in MatchDTO con MatchDTO.from(...) → nel JSON esce solo quello che decide il DTO
    // (niente email, ruolo, status o tessera degli account)

    // GET /api/matches → le partite del mio club
    @GetMapping                             // vuota: l'URL resta /api/matches
    public List<MatchDTO> getAllMatches() { // List = tante partite, non una
        List<MatchDTO> result = new ArrayList<>();
        // per ogni Match (Entity) che arriva dal Service, creo il suo MatchDTO
        for (Match match : matchService.getAllMatches()) {
            result.add(MatchDTO.from(match));
        }
        return result;
    }

    // GET /api/matches/disputed → le contestate di tutti i club, solo per l'admin dell'app
    @GetMapping("/disputed")
    public List<MatchDTO> getDisputedMatches() {
        List<MatchDTO> result = new ArrayList<>();
        for (Match match : matchService.getDisputedMatches()) {
            result.add(MatchDTO.from(match));
        }
        return result;
    }

    // GET /api/matches/1 → {id} è la parte variabile dell'indirizzo
    @GetMapping("/{id}")
    public MatchDTO getMatch(@PathVariable Long id) {   // legge "1" dall'URL e lo converte in Long
        // il Service controlla l'id: 400 se ≤ 0, 404 se la partita non esiste
        return MatchDTO.from(matchService.getMatchById(id));
    }

    // POST /api/matches → crea una partita SCHEDULED, restituisce il suo id
    @PostMapping
    public Long createMatch(@Valid @RequestBody CreateMatchRequestDTO request,
                            @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());

        return matchService.createMatch(request, accountId);
    }

    // POST /api/matches/6/start → AVVIO PARTITA: la mette IN_PROGRESS e crea il primo set vuoto
    @PostMapping("/{id}/start")
    public MatchDTO startMatch(@PathVariable Long id) {
        return MatchDTO.from(matchService.startMatch(id));
    }

    // PATCH /api/matches/6/cancel → annulla una partita da iniziare o in corso (niente Body)
    @PatchMapping("/{id}/cancel")
    public MatchDTO cancelMatch(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());   // id dell'account dal token
        return MatchDTO.from(matchService.cancelMatch(id, accountId));
    }

    // PATCH /api/matches/6/sets/1  con Body { "player1Points": 11, "player2Points": 7 }
    // @AuthenticationPrincipal Jwt jwt → Spring passa il token JWT già verificato (chi sta segnando i punti)
    @PatchMapping("/{id}/sets/{setNumber}")
    public MatchDTO updateSet(@PathVariable Long id,
                              @PathVariable Integer setNumber,
                              @RequestBody UpdateSetRequestDTO request,
                              @AuthenticationPrincipal Jwt jwt) {
        // subject del token = id dell'ACCOUNT (lo mette AuthService al login), arriva come String → Long
        Long accountId = Long.valueOf(jwt.getSubject());
        // Passa tutto al Service (anche chi è loggato), poi converte il risultato in DTO
        return MatchDTO.from(matchService.updateSet(id, setNumber, request, accountId));
    }

    // PATCH /api/matches/6/confirm → il giocatore loggato conferma il risultato (niente Body)
    @PatchMapping("/{id}/confirm")
    public MatchDTO confirmMatch(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());   // id dell'account dal token
        return MatchDTO.from(matchService.confirmMatch(id, accountId));
    }

    // PATCH /api/matches/6/reject → il giocatore loggato rifiuta il risultato → DISPUTED (contestata)
    @PatchMapping("/{id}/reject")
    public MatchDTO rejectMatch(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return MatchDTO.from(matchService.rejectMatch(id, accountId));
    }

    // PATCH /api/matches/6/resolve → arbitro o admin decidono una partita DISPUTED (azione nel Body)
    @PatchMapping("/{id}/resolve")
    public MatchDTO resolveMatch(@PathVariable Long id,                        // id della partita dall'URL
                                 @AuthenticationPrincipal Jwt jwt,              // token: chi sta decidendo
                                 @RequestBody ResolveMatchRequestDTO request) { // Body: azione + winnerId
        Long accountId = Long.valueOf(jwt.getSubject());                        // id dell'account dal token
        boolean isAdmin = "ADMIN".equals(jwt.getClaimAsString("role"));         // true solo per l'admin
        return MatchDTO.from(matchService.resolveMatch(id, accountId, request, isAdmin));
    }

    // PATCH /api/matches/6/correction → SOLO admin: corregge una partita FINISHED (o DISPUTED passata a lui)
    @PatchMapping("/{id}/correction")
    public MatchDTO correctMatch(@PathVariable Long id,
                                 @AuthenticationPrincipal Jwt jwt,
                                 @Valid @RequestBody CorrectionRequestDTO request) {
        Long accountId = Long.valueOf(jwt.getSubject());
        boolean isAdmin = "ADMIN".equals(jwt.getClaimAsString("role"));
        return MatchDTO.from(matchService.correctMatch(id, accountId, request, isAdmin));
    }

}