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

    // ===== Classifica del girone (ClassificaSquadre.asp): dati della SQUADRA, non dell'atleta =====
    // codice SQUADRA FITeT (dal link Percentuali.asp della classifica del girone)
    @Column(name = "team_code")
    private Integer teamCode;

    // posizione UFFICIALE nella classifica del girone (più aggiornata di "position")
    @Column(name = "standing_position")
    private Integer standingPosition;

    // quante squadre ci sono nel girone
    @Column(name = "standing_teams")
    private Integer standingTeams;

    // punti in classifica
    @Column(name = "standing_points")
    private Integer standingPoints;

    // incontri disputati (squadra contro squadra)
    @Column(name = "ties_played")
    private Integer tiesPlayed;

    @Column(name = "ties_won")
    private Integer tiesWon;

    @Column(name = "ties_drawn")
    private Integer tiesDrawn;

    @Column(name = "ties_lost")
    private Integer tiesLost;

    // partite singole vinte da TUTTA la squadra
    @Column(name = "team_games_won")
    private Integer teamGamesWon;

    @Column(name = "team_games_lost")
    private Integer teamGamesLost;

    @Column(name = "team_sets_won")
    private Integer teamSetsWon;

    @Column(name = "team_sets_lost")
    private Integer teamSetsLost;

    // quando abbiamo letto la classifica del girone
    @Column(name = "standing_update")
    private LocalDateTime standingUpdate;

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

    public Integer getTeamCode() {
        return teamCode;
    }

    public void setTeamCode(Integer teamCode) {
        this.teamCode = teamCode;
    }

    public Integer getStandingPosition() {
        return standingPosition;
    }

    public void setStandingPosition(Integer standingPosition) {
        this.standingPosition = standingPosition;
    }

    public Integer getStandingTeams() {
        return standingTeams;
    }

    public void setStandingTeams(Integer standingTeams) {
        this.standingTeams = standingTeams;
    }

    public Integer getStandingPoints() {
        return standingPoints;
    }

    public void setStandingPoints(Integer standingPoints) {
        this.standingPoints = standingPoints;
    }

    public Integer getTiesPlayed() {
        return tiesPlayed;
    }

    public void setTiesPlayed(Integer tiesPlayed) {
        this.tiesPlayed = tiesPlayed;
    }

    public Integer getTiesWon() {
        return tiesWon;
    }

    public void setTiesWon(Integer tiesWon) {
        this.tiesWon = tiesWon;
    }

    public Integer getTiesDrawn() {
        return tiesDrawn;
    }

    public void setTiesDrawn(Integer tiesDrawn) {
        this.tiesDrawn = tiesDrawn;
    }

    public Integer getTiesLost() {
        return tiesLost;
    }

    public void setTiesLost(Integer tiesLost) {
        this.tiesLost = tiesLost;
    }

    public Integer getTeamGamesWon() {
        return teamGamesWon;
    }

    public void setTeamGamesWon(Integer teamGamesWon) {
        this.teamGamesWon = teamGamesWon;
    }

    public Integer getTeamGamesLost() {
        return teamGamesLost;
    }

    public void setTeamGamesLost(Integer teamGamesLost) {
        this.teamGamesLost = teamGamesLost;
    }

    public Integer getTeamSetsWon() {
        return teamSetsWon;
    }

    public void setTeamSetsWon(Integer teamSetsWon) {
        this.teamSetsWon = teamSetsWon;
    }

    public Integer getTeamSetsLost() {
        return teamSetsLost;
    }

    public void setTeamSetsLost(Integer teamSetsLost) {
        this.teamSetsLost = teamSetsLost;
    }

    public LocalDateTime getStandingUpdate() {
        return standingUpdate;
    }

    public void setStandingUpdate(LocalDateTime standingUpdate) {
        this.standingUpdate = standingUpdate;
    }
}
