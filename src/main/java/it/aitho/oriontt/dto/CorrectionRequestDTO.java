package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.CloseReason;
import it.aitho.oriontt.entities.CorrectionType;
import jakarta.validation.constraints.Size;

import java.util.List;

// Body della correzione admin
public class CorrectionRequestDTO {
    private CorrectionType type;                 // SETS · WINNER · CANCEL
    private List<UpdateSetRequestDTO> sets;      // solo SETS: tutti i set in ordine (1°, 2°, 3°…)
    private Long winnerId;                       // solo WINNER
    private CloseReason closeReason;             // solo WINNER: RETIRED o WALKOVER
    @Size(max = 500)                             // come la colonna nel DB
    private String reason;                       // SEMPRE obbligatorio: perché si corregge

    public CorrectionType getType() {
        return type;
    }

    public void setType(CorrectionType type) {
        this.type = type;
    }

    public List<UpdateSetRequestDTO> getSets() {
        return sets;
    }

    public void setSets(List<UpdateSetRequestDTO> sets) {
        this.sets = sets;
    }

    public Long getWinnerId() {
        return winnerId;
    }

    public void setWinnerId(Long winnerId) {
        this.winnerId = winnerId;
    }

    public CloseReason getCloseReason() {
        return closeReason;
    }

    public void setCloseReason(CloseReason closeReason) {
        this.closeReason = closeReason;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}