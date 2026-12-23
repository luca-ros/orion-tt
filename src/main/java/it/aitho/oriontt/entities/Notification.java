package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Una riga = una notifica per UN account
// Se gli admin da avvisare sono due, si creano due righe
@Entity
@Table(name = "notifications")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // chi riceve la notifica: molte notifiche, lo stesso account
    @ManyToOne(optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    // varchar invece di ENUM di MySQL, come in ClubMembership
    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, columnDefinition = "varchar(30)")
    private NotificationType type;

    // testo mostrato all'utente
    @Column(name = "message", nullable = false)
    private String message;

    // id dell'oggetto da aprire: quale oggetto sia lo dice "type"
    // non è una foreign key, perché può puntare a tabelle diverse
    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // null = non letta; con la data sappiamo anche QUANDO è stata letta
    @Column(name = "read_at")
    private LocalDateTime readAt;

    // costruttore vuoto per JPA
    public Notification() {
    }

    public Long getId() {
        return id;
    }

    public Account getAccount() {
        return account;
    }

    public void setAccount(Account account) {
        this.account = account;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Long getReferenceId() {
        return referenceId;
    }

    public void setReferenceId(Long referenceId) {
        this.referenceId = referenceId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }
}