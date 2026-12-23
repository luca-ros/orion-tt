package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.NotificationDTO;
import it.aitho.oriontt.entities.Notification;
import it.aitho.oriontt.repositories.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    // GET /api/notifications → ultime 10 dell'account, dalla più recente
    // nessuna notifica = lista vuota [], non è un errore 404
    public List<NotificationDTO> getMyNotifications(Long accountId) {
        List<NotificationDTO> result = new ArrayList<>();
        for (Notification n : notificationRepository.findTop10ByAccountIdOrderByCreatedAtDesc(accountId)) {
            result.add(toDTO(n));   // Entity → DTO
        }
        return result;
    }

    // segna come letta una notifica di chi chiama
    public NotificationDTO markAsRead(Long id, Long accountId) {

        // 404 se non esiste oppure se è di un altro account
        Notification notification = notificationRepository.findByIdAndAccountId(id, accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));

        // se è già letta non cambia nulla: resta la data della prima lettura
        if (notification.getReadAt() == null) {
            notification.setReadAt(LocalDateTime.now());
            notificationRepository.save(notification);   // ha già un id → UPDATE
        }
        return toDTO(notification);
    }

    // Entity → DTO: stesso ordine dei parametri del costruttore
    private NotificationDTO toDTO(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getMessage(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt());
    }
}