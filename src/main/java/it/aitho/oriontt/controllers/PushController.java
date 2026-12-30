package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.PushConfigDTO;
import it.aitho.oriontt.dto.PushSubscriptionRequestDTO;
import it.aitho.oriontt.dto.PushUnsubscribeRequestDTO;
import it.aitho.oriontt.services.PushService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

// Notifiche sul telefono: attiva e spegne UN telefono dell'account loggato
@RestController
@RequestMapping("/api/push")
public class PushController {

    private final PushService pushService;

    public PushController(PushService pushService) {
        this.pushService = pushService;
    }

    // GET /api/push/config → la chiave pubblica che serve al browser
    @GetMapping("/config")
    public PushConfigDTO getConfig() {
        return new PushConfigDTO(pushService.getPublicKey());
    }

    // POST /api/push/subscriptions → 204: interruttore acceso su questo telefono
    @PostMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void subscribe(@Valid @RequestBody PushSubscriptionRequestDTO request,
                          @AuthenticationPrincipal Jwt jwt) {
        pushService.subscribe(Long.valueOf(jwt.getSubject()), request);   // CHI: dal token
    }

    // DELETE /api/push/subscriptions → 204: interruttore spento, o uscita dall'account
    @DeleteMapping("/subscriptions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unsubscribe(@Valid @RequestBody PushUnsubscribeRequestDTO request,
                            @AuthenticationPrincipal Jwt jwt) {
        pushService.unsubscribe(Long.valueOf(jwt.getSubject()), request.getEndpoint());
    }
}
