package it.aitho.oriontt.dto;

// Risposta del login: il token + quello che serve al frontend per sapere chi sei
public class LoginResponseDTO {

    private String token;        // da mandare in ogni richiesta: Authorization: Bearer <token>
    private String role;         // ADMIN / PLAYER → il FE mostra o nasconde il pannello admin
    private Long accountId;
    private Long playerId;       // per aprire /players/{id}/profile (null per l'admin)

    public LoginResponseDTO(String token, String role, Long accountId, Long playerId) {
        this.token = token;
        this.role = role;
        this.accountId = accountId;
        this.playerId = playerId;
    }

    public String getToken() { return token; }
    public String getRole() { return role; }
    public Long getAccountId() { return accountId; }
    public Long getPlayerId() { return playerId; }
}