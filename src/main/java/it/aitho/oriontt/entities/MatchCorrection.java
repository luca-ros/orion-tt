package it.aitho.oriontt.entities;

import jakarta.persistence.*;
import java.time.LocalDateTime;

// Una riga per OGNI correzione dell'admin: chi, quando, perché, prima e dopo
@Entity
@Table(name = "match_corrections")
public class MatchCorrection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "match_id")
    private Match match;

    @Column(name = "admin_account_id")
    private Long adminAccountId;          // chi ha corretto

    @Column(name = "created_at")
    private LocalDateTime createdAt;      // quando

    @Enumerated(EnumType.STRING)
    @Column(name = "type")
    private CorrectionType type;          // SETS · WINNER · CANCEL

    @Column(name = "reason", length = 500)
    private String reason;                // perché

    @Column(name = "old_value", length = 500)
    private String oldValue;              // com'era (testo leggibile)

    @Column(name = "new_value", length = 500)
    private String newValue;              // com'è diventata

    public MatchCorrection() { }          // costruttore vuoto per JPA

    public MatchCorrection(Match match, Long adminAccountId, CorrectionType type,
                           String reason, String oldValue, String newValue) {
        this.match = match;
        this.adminAccountId = adminAccountId;
        this.createdAt = LocalDateTime.now();
        this.type = type;
        this.reason = reason;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    public Long getId() {
        return id;
    }

    public Match getMatch() {
        return match;
    }

    public Long getAdminAccountId() {
        return adminAccountId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public CorrectionType getType() {
        return type;
    }

    public String getReason() {
        return reason;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }
}