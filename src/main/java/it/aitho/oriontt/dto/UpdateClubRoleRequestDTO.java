package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ClubRole;
import jakarta.validation.constraints.NotNull;

// DTO di richiesta: { "role": "ADMIN" } oppure { "role": "MEMBER" }
public class UpdateClubRoleRequestDTO {

    @NotNull   // se manca → 400
    private ClubRole role;

    public ClubRole getRole() {
        return role;
    }

    public void setRole(ClubRole role) {
        this.role = role;
    }
}