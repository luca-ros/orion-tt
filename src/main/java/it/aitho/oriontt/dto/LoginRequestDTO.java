package it.aitho.oriontt.dto;

// Body di POST /api/auth/login → { "email": "...", "password": "..." }
public class LoginRequestDTO {

    private String email;
    private String password;

    public LoginRequestDTO() {          // costruttore vuoto: serve a Jackson
    }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}