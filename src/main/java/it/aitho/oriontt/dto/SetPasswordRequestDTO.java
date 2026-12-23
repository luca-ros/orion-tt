package it.aitho.oriontt.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body di POST /api/auth/password
public class SetPasswordRequestDTO {

    @NotBlank
    private String token;   // il codice arrivato nel link

    @NotBlank
    @Size(min = 8, max = 72)
    private String password;   // 72 = limite di BCrypt

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
