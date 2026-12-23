package it.aitho.oriontt.dto;

import java.time.LocalDateTime;

// DTO di risposta: un invito mandato, visto dall'admin del club
public class ClubInvitationDTO {

    private Long id;   // serve per annullarlo
    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;

    public ClubInvitationDTO(Long id, String email, LocalDateTime createdAt, LocalDateTime expiresAt) {
        this.id = id;
        this.email = email;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}
