package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Una riga = un telefono (o browser) su cui un account ha attivato le notifiche
// Chi usa telefono e PC ha due righe
@Entity
@Table(name = "push_subscriptions")
public class PushSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // chi riceve: molti telefoni, lo stesso account
    @ManyToOne(optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    // indirizzo del telefono presso Google, Apple o Mozilla: è unico, un telefono non sta su due account
    @Column(name = "endpoint", nullable = false, unique = true, length = 700)
    private String endpoint;

    // le due chiavi del telefono: servono per cifrare il testo
    @Column(name = "p256dh", nullable = false, length = 100)
    private String p256dh;

    @Column(name = "auth", nullable = false, length = 50)
    private String auth;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    // costruttore vuoto per JPA
    public PushSubscription() {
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

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getP256dh() {
        return p256dh;
    }

    public void setP256dh(String p256dh) {
        this.p256dh = p256dh;
    }

    public String getAuth() {
        return auth;
    }

    public void setAuth(String auth) {
        this.auth = auth;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
