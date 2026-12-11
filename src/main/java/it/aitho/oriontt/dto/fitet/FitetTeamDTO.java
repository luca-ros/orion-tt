package it.aitho.oriontt.dto.fitet;

import java.util.List;

// Squadra attuale dell'atleta, come la vede il frontend (blocchi "Appartenenza" e "La tua squadra")
// played / won / lost = partite singole dell'ATLETA · ties* e teamGames* = numeri della SQUADRA (classifica del girone)
public class FitetTeamDTO {

    private String season;
    private String championship;
    private String teamName;
    private Integer groupCode;
    private Integer seasonCode;
    private Integer position;
    private Integer played;
    private Integer won;
    private Integer lost;
    private Integer standingPosition;
    private Integer standingTeams;
    private Integer standingPoints;
    private Integer tiesPlayed;
    private Integer tiesWon;
    private Integer tiesDrawn;
    private Integer tiesLost;
    private Integer teamGamesWon;
    private Integer teamGamesLost;
    private Integer teamSetsWon;
    private Integer teamSetsLost;
    private List<FitetTieDTO> lastTies;   // ultimi incontri GIOCATI, dal più vecchio al più recente (max 5)

    public FitetTeamDTO(String season, String championship, String teamName, Integer groupCode, Integer seasonCode, Integer position, Integer played, Integer won, Integer lost, Integer standingPosition, Integer standingTeams, Integer standingPoints, Integer tiesPlayed, Integer tiesWon, Integer tiesDrawn, Integer tiesLost, Integer teamGamesWon, Integer teamGamesLost, Integer teamSetsWon, Integer teamSetsLost, List<FitetTieDTO> lastTies) {
        this.season = season;
        this.championship = championship;
        this.teamName = teamName;
        this.groupCode = groupCode;
        this.seasonCode = seasonCode;
        this.position = position;
        this.played = played;
        this.won = won;
        this.lost = lost;
        this.standingPosition = standingPosition;
        this.standingTeams = standingTeams;
        this.standingPoints = standingPoints;
        this.tiesPlayed = tiesPlayed;
        this.tiesWon = tiesWon;
        this.tiesDrawn = tiesDrawn;
        this.tiesLost = tiesLost;
        this.teamGamesWon = teamGamesWon;
        this.teamGamesLost = teamGamesLost;
        this.teamSetsWon = teamSetsWon;
        this.teamSetsLost = teamSetsLost;
        this.lastTies = lastTies;
    }

    public String getSeason() {
        return season;
    }

    public String getChampionship() {
        return championship;
    }

    public String getTeamName() {
        return teamName;
    }

    public Integer getGroupCode() {
        return groupCode;
    }

    public Integer getSeasonCode() {
        return seasonCode;
    }

    public Integer getPosition() {
        return position;
    }

    public Integer getPlayed() {
        return played;
    }

    public Integer getWon() {
        return won;
    }

    public Integer getLost() {
        return lost;
    }

    public Integer getStandingPosition() {
        return standingPosition;
    }

    public Integer getStandingTeams() {
        return standingTeams;
    }

    public Integer getStandingPoints() {
        return standingPoints;
    }

    public Integer getTiesPlayed() {
        return tiesPlayed;
    }

    public Integer getTiesWon() {
        return tiesWon;
    }

    public Integer getTiesDrawn() {
        return tiesDrawn;
    }

    public Integer getTiesLost() {
        return tiesLost;
    }

    public Integer getTeamGamesWon() {
        return teamGamesWon;
    }

    public Integer getTeamGamesLost() {
        return teamGamesLost;
    }

    public Integer getTeamSetsWon() {
        return teamSetsWon;
    }

    public Integer getTeamSetsLost() {
        return teamSetsLost;
    }

    public List<FitetTieDTO> getLastTies() {
        return lastTies;
    }
}
