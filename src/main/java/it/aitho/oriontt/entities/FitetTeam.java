package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;

// Squadra ATTUALE dell'atleta nei campionati FITeT (1ª riga di "Campionati a squadre" nella pagina dettaglio)
// Una riga per atleta: a ogni refresh si sovrascrive. La squadra cambia ogni stagione, per questo c'è "season"
@Entity
@Table(name = "fitet_teams")
public class FitetTeam {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "athlete_id", unique = true, nullable = false)
    private String athleteId;

    @Column(name = "season")
    private String season;              // es. "2026/27"

    @Column(name = "championship")
    private String championship;        // es. "D/3 Gir.B" (testo FITeT, formato variabile)

    @Column(name = "team_name")
    private String teamName;            // es. "A.S. FIAMMA MICO RIPOSTO ORION"

    @Column(name = "group_code")
    private Integer groupCode;          // CAMP nel link del girone: chiave più affidabile del testo

    @Column(name = "season_code")
    private Integer seasonCode;         // ANNATA nel link del girone

    @Column(name = "position")
    private Integer position;           // posizione della squadra nel girone (può essere in ritardo)

    @Column(name = "played")
    private Integer played;             // partite individuali disputate dall'atleta in questo campionato

    @Column(name = "won")
    private Integer won;

    @Column(name = "lost")
    private Integer lost;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;   // quando l'abbiamo letta NOI

    public FitetTeam() {}

    public Long getId() {
        return id;
    }

    public String getAthleteId() {
        return athleteId;
    }

    public void setAthleteId(String athleteId) {
        this.athleteId = athleteId;
    }

    public String getSeason() {
        return season;
    }

    public void setSeason(String season) {
        this.season = season;
    }

    public String getChampionship() {
        return championship;
    }

    public void setChampionship(String championship) {
        this.championship = championship;
    }

    public String getTeamName() {
        return teamName;
    }

    public void setTeamName(String teamName) {
        this.teamName = teamName;
    }

    public Integer getGroupCode() {
        return groupCode;
    }

    public void setGroupCode(Integer groupCode) {
        this.groupCode = groupCode;
    }

    public Integer getSeasonCode() {
        return seasonCode;
    }

    public void setSeasonCode(Integer seasonCode) {
        this.seasonCode = seasonCode;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public Integer getPlayed() {
        return played;
    }

    public void setPlayed(Integer played) {
        this.played = played;
    }

    public Integer getWon() {
        return won;
    }

    public void setWon(Integer won) {
        this.won = won;
    }

    public Integer getLost() {
        return lost;
    }

    public void setLost(Integer lost) {
        this.lost = lost;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    public void setLastUpdate(LocalDateTime lastUpdate) {
        this.lastUpdate = lastUpdate;
    }
}
