package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.NotificationDTO;
import it.aitho.oriontt.entities.Notification;
import it.aitho.oriontt.repositories.NotificationRepository;
import org.springframework.stereotype.Service;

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

    // Entity → DTO: stesso ordine dei parametri del costruttore
    private NotificationDTO toDTO(Notification n) {
        return new NotificationDTO(n.getId(), n.getType(), n.getMessage(), n.getReferenceId(),
                n.getCreatedAt(), n.getReadAt());
    }
}