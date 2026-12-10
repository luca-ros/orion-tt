package it.aitho.oriontt.dto.fitet;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class FitetRankingResponseDTO {

    private String athleteId;
    private Integer points;
    private Integer position;
    private String category;
    private LocalDateTime lastUpdate;
    private LocalDate rankingDate;

    public FitetRankingResponseDTO(String athleteId, Integer points, Integer position, String category, LocalDateTime lastUpdate, LocalDate rankingDate) {
        this.athleteId = athleteId;
        this.points = points;
        this.position = position;
        this.category = category;
        this.lastUpdate = lastUpdate;
        this.rankingDate = rankingDate;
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
}
