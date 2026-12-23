package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Una riga = l'admin di un club ha invitato UNA email
// Il link è personale: vale già come approvazione, quindi si usa una volta sola
@Entity
@Table(name = "club_invitations")
public class ClubInvitation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "club_id", nullable = false)
    private Club club;

    // l'admin che ha mandato l'invito: il suo nome compare nell'email
    @ManyToOne(optional = false)
    @JoinColumn(name = "invited_by_account_id", nullable = false)
    private Account invitedBy;

    // non è una foreign key: chi riceve l'invito può non avere ancora un account
    @Column(name = "email", nullable = false)
    private String email;

    // nel DB va solo l'hash del codice contenuto nel link
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    // null = non ancora accettato
    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    // costruttore vuoto per JPA
    public ClubInvitation() {
    }

    public Long getId() {
        return id;
    }

    public Club getClub() {
        return club;
    }

    public void setClub(Club club) {
        this.club = club;
    }

    public Account getInvitedBy() {
        return invitedBy;
    }

    public void setInvitedBy(Account invitedBy) {
        this.invitedBy = invitedBy;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public LocalDateTime getAcceptedAt() {
        return acceptedAt;
    }

    public void setAcceptedAt(LocalDateTime acceptedAt) {
        this.acceptedAt = acceptedAt;
    }
}
