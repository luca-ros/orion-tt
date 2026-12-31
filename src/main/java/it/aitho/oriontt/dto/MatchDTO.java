package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.CloseReason;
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

    // conferma: servono al frontend per decidere a chi mostrare i pulsanti Conferma / Rifiuta
    private MatchPlayerDTO closedBy;    // chi ha chiuso l'ultimo set (giocatore o arbitro esterno) · null finché si gioca
    private boolean player1Confirmed;   // player1 ha confermato il risultato?
    private boolean player2Confirmed;   // player2 ha confermato il risultato?

    // contestazione: servono al frontend per mostrare chi decide e i pulsanti giusti
    private boolean escalatedToAdmin;   // true = decide l'admin · false = l'arbitro terzo (closedBy)
    private MatchPlayerDTO disputedBy;  // chi ha rifiutato il risultato · null se mai contestata
    private CloseReason closeReason;    // NORMAL · RETIRED · WALKOVER · null se non ancora chiusa

    // annullamento: serve al frontend per mostrare il pulsante anche a chi ha creato la partita
    private MatchPlayerDTO createdBy;   // null nelle partite vecchie

    // club in cui si è giocata: il frontend ci filtra classifica e partite del club · null = nessun club
    private Long clubId;

    public MatchDTO(Long id, MatchStatus status, Date plannedDate, LocalDateTime finishedAt,
                    MatchPlayerDTO player1, MatchPlayerDTO player2, MatchPlayerDTO winner,
                    List<MatchSetDTO> sets,
                    MatchPlayerDTO closedBy, boolean player1Confirmed, boolean player2Confirmed,
                    boolean escalatedToAdmin, MatchPlayerDTO disputedBy, CloseReason closeReason,
                    MatchPlayerDTO createdBy, Long clubId) {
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
        this.escalatedToAdmin = escalatedToAdmin;
        this.disputedBy = disputedBy;
        this.closeReason = closeReason;
        this.createdBy = createdBy;
        this.clubId = clubId;
    }   // ← qui si CHIUDE il costruttore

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
                match.isPlayer2Confirmed(),
                match.isEscalatedToAdmin(),                //  chi decide la contestazione
                MatchPlayerDTO.from(match.getDisputedBy()),//  chi ha rifiutato (null se mai contestata)
                match.getCloseReason(),                    //  come si è chiusa
                MatchPlayerDTO.from(match.getCreatedBy()), //  chi l'ha creata (null nelle partite vecchie)
                match.getClub() == null ? null : match.getClub().getId()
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
    // per i boolean "is..." → nel JSON escono senza "is": "player1Confirmed", "escalatedToAdmin"…
    public boolean isPlayer1Confirmed() { return player1Confirmed; }
    public boolean isPlayer2Confirmed() { return player2Confirmed; }
    public boolean isEscalatedToAdmin() { return escalatedToAdmin; }
    public MatchPlayerDTO getDisputedBy() { return disputedBy; }
    public CloseReason getCloseReason() { return closeReason; }
    public MatchPlayerDTO getCreatedBy() { return createdBy; }
    public Long getClubId() { return clubId; }
}