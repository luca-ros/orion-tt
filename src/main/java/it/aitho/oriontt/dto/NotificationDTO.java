package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.NotificationType;

import java.time.LocalDateTime;

// DTO di risposta: costruttore e getter, niente setter
// L'account non c'è: chi chiama riceve solo le proprie notifiche
public class NotificationDTO {

    private Long id;                  // serve per segnarla come letta
    private NotificationType type;    // il frontend sceglie icona e pagina da aprire
    private String message;
    private Long referenceId;         // es. id della partita da confermare
    private LocalDateTime createdAt;
    private LocalDateTime readAt;     // null = non letta

    // il costruttore ASSEGNA: una riga per ogni campo
    public NotificationDTO(Long id, NotificationType type, String message, Long referenceId,
                           LocalDateTime createdAt, LocalDateTime readAt) {
        this.id = id;
        this.type = type;
        this.message = message;
        this.referenceId = referenceId;
        this.createdAt = createdAt;
        this.readAt = readAt;
    }

    public Long getId() {
        return id;
    }

    public NotificationType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }

    public Long getReferenceId() {
        return referenceId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }
}