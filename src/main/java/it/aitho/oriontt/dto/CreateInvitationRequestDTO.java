package it.aitho.oriontt.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Body di POST /api/clubs/me/invitations
public class CreateInvitationRequestDTO {

    @NotBlank
    @Email
    @Size(max = 255)   // come la colonna nel DB
    private String email;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
