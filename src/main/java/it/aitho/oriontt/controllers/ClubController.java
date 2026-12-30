package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.*;
import it.aitho.oriontt.entities.MembershipStatus;
import it.aitho.oriontt.services.ClubService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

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
    public List<ClubListItemDTO> getClubs() {
        return clubService.getClubs();   // nessuna logica qui: passa tutto al Service
    }

    // GET /api/clubs/me → il mio club o la mia richiesta in attesa · 204 se non ho un club
    @GetMapping("/me")
    public ResponseEntity<MyClubDTO> getMyClub(@AuthenticationPrincipal Jwt jwt) {
        MyClubDTO mine = clubService.getMyClub(Long.valueOf(jwt.getSubject()));
        return mine == null ? ResponseEntity.noContent().build() : ResponseEntity.ok(mine);
    }

    // GET /api/clubs/me/members → i compagni di club (solo nomi), per tutti i membri
    @GetMapping("/me/members")
    public List<ClubMateDTO> getMyClubMates(@AuthenticationPrincipal Jwt jwt) {
        return clubService.getMyClubMates(Long.valueOf(jwt.getSubject()));
    }

    // POST /api/clubs → crea un club, chi lo crea ne diventa admin
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)   // 201: è stata creata una risorsa nuova
    public ClubDTO createClub(@AuthenticationPrincipal Jwt jwt,
                              @Valid @RequestBody CreateClubRequestDTO request) {
        Long accountId = Long.valueOf(jwt.getSubject());   // CHI: dal token, mai dal body
        return clubService.createClub(accountId, request);
    }

    // PUT /api/clubs/me → l'admin modifica il suo club
    // PUT e non PATCH: si mandano sempre tutti i dati del club
    @PutMapping("/me")
    public ClubDTO updateMyClub(@AuthenticationPrincipal Jwt jwt,
                                @Valid @RequestBody CreateClubRequestDTO request) {
        Long accountId = Long.valueOf(jwt.getSubject());   // CHI: dal token, e da lì si ricava il club
        return clubService.updateMyClub(accountId, request);
    }

    // POST /api/clubs/1/memberships → chiedo di entrare nel club 1
    @PostMapping("/{id}/memberships")
    @ResponseStatus(HttpStatus.CREATED)
    public ClubMembershipDTO requestMembership(@PathVariable  Long id,
                                               @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());   // CHI: dal token
        return clubService.requestMembership(id, accountId);
    }

    // PATCH /api/clubs/memberships/15/approve → l'admin del club approva la richiesta 15
    @PatchMapping("/memberships/{id}/approve")
    public ClubMembershipDTO approveMembership(@PathVariable Long id,
                                               @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());   // CHI sta approvando: dal token
        return clubService.approveMembership(id, accountId);
    }

    // GET /api/clubs/me/memberships?status=PENDING → richieste in attesa del MIO club
    // con status=APPROVED restituisce i membri
    @GetMapping("/me/memberships")
    public List<ClubMemberDTO> getMyClubMemberships(@RequestParam MembershipStatus status,
                                                    @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return clubService.getMyClubMemberships(accountId, status);
    }

    // DELETE /api/clubs/memberships/15 → l'admin del club rifiuta la richiesta 15
    @DeleteMapping("/memberships/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)   // 204: fatto, nessun Body nella risposta
    public void rejectMembership(@PathVariable Long id,
                                 @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        clubService.rejectMembership(id, accountId);
    }

    // DELETE /api/clubs/me/membership → esco dal mio club, o annullo la mia richiesta
    @DeleteMapping("/me/membership")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveClub(@AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        clubService.leaveClub(accountId);
    }

    // PATCH /api/clubs/memberships/20/role → l'admin cambia il ruolo di un membro
    @PatchMapping("/memberships/{id}/role")
    public ClubMembershipDTO updateRole(@PathVariable Long id,
                                        @Valid @RequestBody UpdateClubRoleRequestDTO request,
                                        @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return clubService.updateRole(id, request.getRole(), accountId);
    }
}
