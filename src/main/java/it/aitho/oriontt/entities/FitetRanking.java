package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fitet_rankings")
public class FitetRanking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "athlete_id", unique = true)
    private String athleteId;

    @Column(name = "points")
    private Integer points;

    @Column(name = "position")
    private Integer position;

    @Column(name = "category")
    private String category;

    @Column(name = "last_update")
    private LocalDateTime lastUpdate;

    @Column(name = "ranking_date")
    private LocalDate rankingDate;

    // rilevazione PRECEDENTE (2ª riga dello storico FITeT): serve per le variazioni di punti e posizione
    @Column(name = "previous_points")
    private Integer previousPoints;

    @Column(name = "previous_position")
    private Integer previousPosition;

    @Column(name = "previous_ranking_date")
    private LocalDate previousRankingDate;

    public FitetRanking(){}

    public Long getId() {
        return id;
    }

    public String getAthleteId() {
        return athleteId;
    }

    public void setAthleteId(String athleteId) {
        this.athleteId = athleteId;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }

    public Integer getPosition() {
        return position;
    }

    public void setPosition(Integer position) {
        this.position = position;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    public void setLastUpdate(LocalDateTime lastUpdate) {
        this.lastUpdate = lastUpdate;
    }

    public LocalDate getRankingDate() {
        return rankingDate;
    }

    public void setRankingDate(LocalDate rankingDate) {
        this.rankingDate = rankingDate;
    }

    public Integer getPreviousPoints() {
        return previousPoints;
    }

    public void setPreviousPoints(Integer previousPoints) {
        this.previousPoints = previousPoints;
    }

    public Integer getPreviousPosition() {
        return previousPosition;
    }

    public void setPreviousPosition(Integer previousPosition) {
        this.previousPosition = previousPosition;
    }

    public LocalDate getPreviousRankingDate() {
        return previousRankingDate;
    }

    public void setPreviousRankingDate(LocalDate previousRankingDate) {
        this.previousRankingDate = previousRankingDate;
    }
}
