package it.aitho.oriontt.controllers;

import it.aitho.oriontt.dto.NotificationDTO;
import it.aitho.oriontt.services.NotificationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    // constructor injection: il Service lo passa Spring
    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    // GET /api/notifications → le MIE ultime 10 notifiche
    @GetMapping
    public List<NotificationDTO> getMyNotifications(@AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());   // CHI: dal token
        return notificationService.getMyNotifications(accountId);
    }

    // PATCH /api/notifications/5/read → segno come letta la mia notifica 5
    @PatchMapping("/{id}/read")
    public NotificationDTO markAsRead(@PathVariable Long id,
                                      @AuthenticationPrincipal Jwt jwt) {
        Long accountId = Long.valueOf(jwt.getSubject());
        return notificationService.markAsRead(id, accountId);
    }
}