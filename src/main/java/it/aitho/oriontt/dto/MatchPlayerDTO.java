package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.Player;

// Giocatore DENTRO una partita: solo quello che serve per mostrarlo (niente email, ruolo, tessera...)
public class MatchPlayerDTO {

    private Long id;
    private String firstName;
    private String lastName;

    public MatchPlayerDTO(Long id, String firstName, String lastName) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    // Converte Player (Entity) → MatchPlayerDTO
    // static = si chiama sulla class, senza creare prima un oggetto: MatchPlayerDTO.from(player)
    public static MatchPlayerDTO from(Player player) {
        if (player == null) {
            return null;                    // es. winner di una partita non finita
        }
        if (player.getAccount() == null) {
            // player senza account (account_id NULL): niente NullPointerException, nomi vuoti
            return new MatchPlayerDTO(player.getId(), null, null);
        }
        return new MatchPlayerDTO(
                player.getId(),
                player.getAccount().getFirstName(),   // nome e cognome stanno nell'Account
                player.getAccount().getLastName()
        );
    }

    // solo getter: Jackson li usa per scrivere il JSON
    public Long getId() { return id; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
}