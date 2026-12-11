package it.aitho.oriontt.dto.fitet;

// Squadra attuale dell'atleta, come la vede il frontend (blocco "Appartenenza")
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

    public FitetTeamDTO(String season, String championship, String teamName, Integer groupCode, Integer seasonCode,
                        Integer position, Integer played, Integer won, Integer lost) {
        this.season = season;
        this.championship = championship;
        this.teamName = teamName;
        this.groupCode = groupCode;
        this.seasonCode = seasonCode;
        this.position = position;
        this.played = played;
        this.won = won;
        this.lost = lost;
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
}
