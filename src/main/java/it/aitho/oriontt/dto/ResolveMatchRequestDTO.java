package it.aitho.oriontt.dto;

import it.aitho.oriontt.entities.ResolveAction;

public class ResolveMatchRequestDTO {
    private ResolveAction action;
    private Long winnerId;

    public ResolveMatchRequestDTO() {
    }

    public ResolveAction getAction() {
        return action;
    }

    public void setAction(ResolveAction action) {
        this.action = action;
    }

    public Long getWinnerId() {
        return winnerId;
    }

    public void setWinnerId(Long winnerId) {
        this.winnerId = winnerId;
    }
}
