package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Una riga = "questo account fa parte (o ha chiesto di far parte) di questo club"
// Chi non ha un club non ha nessuna riga qui
@Entity
@Table(name = "club_memberships")
public class ClubMembership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    @ManyToOne(optional = false)
    @JoinColumn(name = "club_id", nullable = false)
    private Club club;

    // columnDefinition: testo normale invece del tipo ENUM di MySQL,
    // così in futuro si aggiunge un valore senza modificare la tabella a mano
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, columnDefinition = "varchar(20)")
    private ClubRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "varchar(20)")
    private MembershipStatus status;

    // quando è stata creata la richiesta o l'appartenenza
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // costruttore vuoto per JPA
    public ClubMembership() {
    }

    public Account getAccount() {
        return account;
    }

    public void setAccount(Account account) {
        this.account = account;
    }

    public Club getClub() {
        return club;
    }

    public void setClub(Club club) {
        this.club = club;
    }

    public ClubRole getRole() {
        return role;
    }

    public void setRole(ClubRole role) {
        this.role = role;
    }

    public MembershipStatus getStatus() {
        return status;
    }

    public void setStatus(MembershipStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }
}