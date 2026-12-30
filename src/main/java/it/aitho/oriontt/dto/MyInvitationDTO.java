package it.aitho.oriontt.dto;

// DTO di risposta: un invito che aspetta l'utente loggato
// arriva dalla sua email, quindi si riconosce anche se non ha aperto il link
public class MyInvitationDTO {

    private Long id;            // serve per accettarlo; il codice del link non esce mai da qui
    private String clubName;
    private String clubCity;
    private String invitedBy;   // nome e cognome dell'admin

    public MyInvitationDTO(Long id, String clubName, String clubCity, String invitedBy) {
        this.id = id;
        this.clubName = clubName;
        this.clubCity = clubCity;
        this.invitedBy = invitedBy;
    }

    // getter: Spring li usa per scrivere il JSON
    public Long getId() {
        return id;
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
}
