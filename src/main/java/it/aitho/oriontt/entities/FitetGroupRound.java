package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Un incontro del CALENDARIO di un girone FITeT (Calendario.asp): squadra di casa contro squadra ospite.
// È dello stesso girone per tutti i giocatori: si salva per girone (seasonCode + groupCode), non per atleta.
@Entity
@Table(name = "fitet_group_rounds",
        uniqueConstraints = @UniqueConstraint(name = "uq_fitet_group_rounds",
                columnNames = {"season_code", "group_code", "round_number", "leg", "home_team"}))
public class FitetGroupRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "season_code", nullable = false)
    private Integer seasonCode;        // ANNATA (es. 41)

    @Column(name = "group_code", nullable = false)
    private Integer groupCode;         // CAMP (es. 2016)

    @Column(name = "round_number", nullable = false)
    private Integer roundNumber;       // giornata (1, 2, 3...)

    @Column(name = "leg", nullable = false)
    private String leg;                // "ANDATA" o "RITORNO"

    @Column(name = "match_date")
    private LocalDate matchDate;       // null se la FITeT non la indica

    @Column(name = "home_team", nullable = false)
    private String homeTeam;           // chi gioca in casa in QUESTO incontro

    @Column(name = "away_team", nullable = false)
    private String awayTeam;

    @Column(name = "home_games")
    private Integer homeGames;         // partite vinte dalla squadra di casa (null = non ancora giocato)

    @Column(name = "away_games")
    private Integer awayGames;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;

    public FitetGroupRound() {}

    public Long getId() {
        return id;
    }

    public Integer getSeasonCode() {
        return seasonCode;
    }

    public void setSeasonCode(Integer seasonCode) {
        this.seasonCode = seasonCode;
    }

    public Integer getGroupCode() {
        return groupCode;
    }

    public void setGroupCode(Integer groupCode) {
        this.groupCode = groupCode;
    }

    public Integer getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(Integer roundNumber) {
        this.roundNumber = roundNumber;
    }

    public String getLeg() {
        return leg;
    }

    public void setLeg(String leg) {
        this.leg = leg;
    }

    public LocalDate getMatchDate() {
        return matchDate;
    }

    public void setMatchDate(LocalDate matchDate) {
        this.matchDate = matchDate;
    }

    public String getHomeTeam() {
        return homeTeam;
    }

    public void setHomeTeam(String homeTeam) {
        this.homeTeam = homeTeam;
    }

    public String getAwayTeam() {
        return awayTeam;
    }

    public void setAwayTeam(String awayTeam) {
        this.awayTeam = awayTeam;
    }

    public Integer getHomeGames() {
        return homeGames;
    }

    public void setHomeGames(Integer homeGames) {
        this.homeGames = homeGames;
    }

    public Integer getAwayGames() {
        return awayGames;
    }

    public void setAwayGames(Integer awayGames) {
        this.awayGames = awayGames;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    public void setLastUpdate(LocalDateTime lastUpdate) {
        this.lastUpdate = lastUpdate;
    }
}
