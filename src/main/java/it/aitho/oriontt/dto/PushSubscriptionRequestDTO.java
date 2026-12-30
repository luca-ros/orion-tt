package it.aitho.oriontt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body di POST /api/push/subscriptions: i dati che il browser dà quando si attivano le notifiche
public class PushSubscriptionRequestDTO {

    @NotBlank
    @Size(max = 700)   // come la colonna nel DB
    private String endpoint;

    @NotBlank
    @Size(max = 100)
    private String p256dh;

    @NotBlank
    @Size(max = 50)
    private String auth;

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
}
