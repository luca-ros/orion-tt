package it.aitho.oriontt.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class EmailUpdateDTO {
    @Email
    @NotBlank
    @Size(max = 255)   // come la colonna nel DB
    private String email;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
