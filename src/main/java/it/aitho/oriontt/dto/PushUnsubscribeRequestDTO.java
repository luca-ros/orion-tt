package it.aitho.oriontt.dto;

import jakarta.validation.constraints.NotBlank;

// Body di DELETE /api/push/subscriptions: quale telefono spegnere
public class PushUnsubscribeRequestDTO {

    @NotBlank
    private String endpoint;

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }
}
