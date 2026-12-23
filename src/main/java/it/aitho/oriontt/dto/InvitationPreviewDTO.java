package it.aitho.oriontt.dto;

// DTO di risposta: cosa vede chi apre il link dell'invito
public class InvitationPreviewDTO {

    private String clubName;
    private String clubCity;
    private String invitedBy;   // nome e cognome dell'admin
    private String email;   // l'invito vale solo per questa
    private boolean hasAccount;   // true = deve accedere, false = crea l'account

    public InvitationPreviewDTO(String clubName, String clubCity, String invitedBy, String email, boolean hasAccount) {
        this.clubName = clubName;
        this.clubCity = clubCity;
        this.invitedBy = invitedBy;
        this.email = email;
        this.hasAccount = hasAccount;
    }

    public String getClubName() {
        return clubName;
    }

    public String getClubCity() {
        return clubCity;
    }

    public String getInvitedBy() {
        return invitedBy;
    }

    public String getEmail() {
        return email;
    }

    public boolean isHasAccount() {
        return hasAccount;
    }
}
