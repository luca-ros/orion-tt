package it.aitho.oriontt.dto;

// DTO di risposta: un giocatore nell'elenco. Solo il nome: l'email non deve uscire
public class PlayerNameDTO {

    private Long id;   // serve per creare una partita
    private String firstName;
    private String lastName;

    public PlayerNameDTO(Long id, String firstName, String lastName) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }
}
