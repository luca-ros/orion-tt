package it.aitho.oriontt.dto;

// Risposta di GET /api/push/config
// publicKey = null → le push non sono configurate su questo server
public class PushConfigDTO {

    private String publicKey;

    public PushConfigDTO(String publicKey) {
        this.publicKey = publicKey;
    }

    public String getPublicKey() {
        return publicKey;
    }
}
