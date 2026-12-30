package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.*;
import it.aitho.oriontt.services.InvitationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class InvitationController {

    private final InvitationService invitationService;

    public InvitationController(InvitationService invitationService) {
        this.invitationService = invitationService;
    }

    // ===== lato admin del club =====

    // POST /api/clubs/me/invitations con Body { "email": "..." } → manda l'invito
    @PostMapping("/clubs/me/invitations")
    @ResponseStatus(HttpStatus.CREATED)
    public ClubInvitationDTO send(@AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody CreateInvitationRequestDTO request) {
        return invitationService.send(Long.valueOf(jwt.getSubject()), request.getEmail());
    }

    // GET /api/clubs/me/invitations → inviti non ancora accettati
    @GetMapping("/clubs/me/invitations")
    public List<ClubInvitationDTO> getMine(@AuthenticationPrincipal Jwt jwt) {
        return invitationService.getMine(Long.valueOf(jwt.getSubject()));
    }

    // DELETE /api/clubs/me/invitations/5 → annulla
    @DeleteMapping("/clubs/me/invitations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        invitationService.cancel(Long.valueOf(jwt.getSubject()), id);
    }

    // ===== lato invitato: {token} è il codice arrivato nel link =====

    // GET /api/invitations/{token} → pubblico
    @GetMapping("/invitations/{token}")
    public InvitationPreviewDTO preview(@PathVariable String token) {
        return invitationService.preview(token);
    }

    // POST /api/invitations/{token}/accept → serve il login
    @PostMapping("/invitations/{token}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@PathVariable String token, @AuthenticationPrincipal Jwt jwt) {
        invitationService.accept(token, Long.valueOf(jwt.getSubject()));
    }

    // GET /api/invitations → gli inviti che aspettano l'utente loggato, riconosciuti dalla sua email
    @GetMapping("/invitations")
    public List<MyInvitationDTO> getReceived(@AuthenticationPrincipal Jwt jwt) {
        return invitationService.getReceived(Long.valueOf(jwt.getSubject()));
    }

    // POST /api/invitations/received/5/accept → accetta senza passare dal link
    @PostMapping("/invitations/received/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acceptReceived(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        invitationService.acceptReceived(Long.valueOf(jwt.getSubject()), id);
    }

    // POST /api/invitations/{token}/register → pubblico: crea l'account e risponde come il login
    @PostMapping("/invitations/{token}/register")
    public LoginResponseDTO register(@PathVariable String token,
                                     @Valid @RequestBody InvitationRegisterRequestDTO request) {
        return invitationService.register(token, request);
    }
}
