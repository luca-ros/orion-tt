package it.aitho.oriontt.dto.fitet;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Risposta di GET /api/fitet/me e POST /api/fitet/me/refresh
public class FitetRankingResponseDTO {

    private String athleteId;
    private Integer points;
    private Integer position;
    private String category;
    private LocalDateTime lastUpdate;
    private LocalDate rankingDate;

    // rilevazione precedente (null se la FITeT ne ha una sola)
    private Integer previousPoints;
    private Integer previousPosition;
    private LocalDate previousRankingDate;

    // squadra attuale (null se l'atleta non gioca campionati a squadre)
    private FitetTeamDTO team;

    public FitetRankingResponseDTO(String athleteId, Integer points, Integer position, String category,
                                   LocalDateTime lastUpdate, LocalDate rankingDate,
                                   Integer previousPoints, Integer previousPosition, LocalDate previousRankingDate,
                                   FitetTeamDTO team) {
        this.athleteId = athleteId;
        this.points = points;
        this.position = position;
        this.category = category;
        this.lastUpdate = lastUpdate;
        this.rankingDate = rankingDate;
        this.previousPoints = previousPoints;
        this.previousPosition = previousPosition;
        this.previousRankingDate = previousRankingDate;
        this.team = team;
    }

    public String getAthleteId() {
        return athleteId;
    }

    public Integer getPoints() {
        return points;
    }

    public Integer getPosition() {
        return position;
    }

    public String getCategory() {
        return category;
    }

    public LocalDateTime getLastUpdate() {
        return lastUpdate;
    }

    public LocalDate getRankingDate() {
        return rankingDate;
    }

    public Integer getPreviousPoints() {
        return previousPoints;
    }

    public Integer getPreviousPosition() {
        return previousPosition;
    }

    public LocalDate getPreviousRankingDate() {
        return previousRankingDate;
    }

    public FitetTeamDTO getTeam() {
        return team;
    }
}
