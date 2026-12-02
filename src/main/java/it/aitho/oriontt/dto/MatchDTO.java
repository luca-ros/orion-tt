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
    private MatchPlayerDTO winner;      // si salva alla chiusura dell'ultimo set · null finché si gioca e se CANCELLED
    private List<MatchSetDTO> sets;

    // NUOVI: servono al frontend per decidere a chi mostrare i pulsanti Conferma / Rifiuta
    private MatchPlayerDTO closedBy;    // chi ha chiuso l'ultimo set (giocatore o arbitro esterno) · null finché si gioca
    private boolean player1Confirmed;   // player1 ha confermato il risultato?
    private boolean player2Confirmed;   // player2 ha confermato il risultato?

    public MatchDTO(Long id, MatchStatus status, Date plannedDate, LocalDateTime finishedAt,
                    MatchPlayerDTO player1, MatchPlayerDTO player2, MatchPlayerDTO winner,
                    List<MatchSetDTO> sets,
                    MatchPlayerDTO closedBy, boolean player1Confirmed, boolean player2Confirmed) {
        this.id = id;
        this.status = status;
        this.plannedDate = plannedDate;
        this.finishedAt = finishedAt;
        this.player1 = player1;
        this.player2 = player2;
        this.winner = winner;
        this.sets = sets;
        this.closedBy = closedBy;
        this.player1Confirmed = player1Confirmed;
        this.player2Confirmed = player2Confirmed;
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
                sets,
                MatchPlayerDTO.from(match.getClosedBy()),  // null finché la partita non è chiusa → from lo gestisce
                match.isPlayer1Confirmed(),
                match.isPlayer2Confirmed()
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
    public MatchPlayerDTO getClosedBy() { return closedBy; }
    // per i boolean "is..." → nel JSON escono come "player1Confirmed" e "player2Confirmed"
    public boolean isPlayer1Confirmed() { return player1Confirmed; }
    public boolean isPlayer2Confirmed() { return player2Confirmed; }
}