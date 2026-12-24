package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ClubRole;

// DTO di risposta: un compagno di club, visto dai membri. Niente email
public class ClubMateDTO {

    private Long membershipId;   // serve all'admin per cambiare il ruolo
    private Long accountId;   // il frontend riconosce "tu"
    private String firstName;
    private String lastName;
    private ClubRole role;

    public ClubMateDTO(Long membershipId, Long accountId, String firstName, String lastName, ClubRole role) {
        this.membershipId = membershipId;
        this.accountId = accountId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.role = role;
    }

    public Long getMembershipId() {
        return membershipId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public ClubRole getRole() {
        return role;
    }
}
