package it.aitho.oriontt.dto.fitet;

import java.time.LocalDate;

// Un incontro della squadra dell'atleta, visto DALLA SUA SQUADRA (ourGames = partite vinte da noi)
public class FitetTieDTO {

    private Integer roundNumber;   // giornata
    private String leg;            // ANDATA / RITORNO
    private LocalDate date;
    private String opponent;
    private boolean home;          // true = in casa
    private Integer ourGames;
    private Integer theirGames;
    private Integer points;        // punti in classifica presi in questo incontro: 3, 2, 1 o 0

    public FitetTieDTO(Integer roundNumber, String leg, LocalDate date, String opponent, boolean home,
                       Integer ourGames, Integer theirGames, Integer points) {
        this.roundNumber = roundNumber;
        this.leg = leg;
        this.date = date;
        this.opponent = opponent;
        this.home = home;
        this.ourGames = ourGames;
        this.theirGames = theirGames;
        this.points = points;
    }

    public Integer getRoundNumber() {
        return roundNumber;
    }

    public String getLeg() {
        return leg;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getOpponent() {
        return opponent;
    }

    public boolean isHome() {
        return home;
    }

    public Integer getOurGames() {
        return ourGames;
    }

    public Integer getTheirGames() {
        return theirGames;
    }

    public Integer getPoints() {
        return points;
    }
}
