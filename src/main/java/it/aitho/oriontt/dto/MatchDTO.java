package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.MatchSet;
import it.aitho.oriontt.entities.MatchStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

// Partita come la vede il client: al posto delle Entity usa MatchPlayerDTO e MatchSetDTO
public class MatchDTO {

    private Long id;
    private MatchStatus status;
    private Date plannedDate;
    private LocalDateTime finishedAt;
    private MatchPlayerDTO player1;
    private MatchPlayerDTO player2;
    private MatchPlayerDTO winner;      // null finché la partita non è FINISHED
    private List<MatchSetDTO> sets;

    public MatchDTO(Long id, MatchStatus status, Date plannedDate, LocalDateTime finishedAt,
                    MatchPlayerDTO player1, MatchPlayerDTO player2, MatchPlayerDTO winner,
                    List<MatchSetDTO> sets) {
        this.id = id;
        this.status = status;
        this.plannedDate = plannedDate;
        this.finishedAt = finishedAt;
        this.player1 = player1;
        this.player2 = player2;
        this.winner = winner;
        this.sets = sets;
    }

    // Converte Match (Entity) → MatchDTO
    public static MatchDTO from(Match match) {

        // set ordinati per numero (1, 2, 3...) e convertiti uno per uno in MatchSetDTO
        List<MatchSet> ordered = new ArrayList<>(match.getMatchSets());
        ordered.sort(Comparator.comparing(MatchSet::getSetNumber));

        List<MatchSetDTO> sets = new ArrayList<>();
        for (MatchSet set : ordered) {
            sets.add(MatchSetDTO.from(set));
        }

        return new MatchDTO(
                match.getId(),
                match.getStatus(),
                match.getPlannedDate(),
                match.getFinishedAt(),
                MatchPlayerDTO.from(match.getPlayer1()),   // from gestisce anche il null
                MatchPlayerDTO.from(match.getPlayer2()),
                MatchPlayerDTO.from(match.getWinner()),
                sets
        );
    }

    public Long getId() { return id; }
    public MatchStatus getStatus() { return status; }
    public Date getPlannedDate() { return plannedDate; }
    public LocalDateTime getFinishedAt() { return finishedAt; }
    public MatchPlayerDTO getPlayer1() { return player1; }
    public MatchPlayerDTO getPlayer2() { return player2; }
    public MatchPlayerDTO getWinner() { return winner; }
    public List<MatchSetDTO> getSets() { return sets; }
}