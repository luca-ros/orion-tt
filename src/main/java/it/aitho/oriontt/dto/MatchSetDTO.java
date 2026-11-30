package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.MatchSet;

// Un set della partita: numero e punti (l'id interno del set non serve al client)
public class MatchSetDTO {

    private Integer setNumber;
    private Integer player1Points;
    private Integer player2Points;

    public MatchSetDTO(Integer setNumber, Integer player1Points, Integer player2Points) {
        this.setNumber = setNumber;
        this.player1Points = player1Points;
        this.player2Points = player2Points;
    }

    // Converte MatchSet (Entity) → MatchSetDTO
    public static MatchSetDTO from(MatchSet set) {
        return new MatchSetDTO(set.getSetNumber(), set.getPlayer1Points(), set.getPlayer2Points());
    }

    public Integer getSetNumber() { return setNumber; }
    public Integer getPlayer1Points() { return player1Points; }
    public Integer getPlayer2Points() { return player2Points; }
}