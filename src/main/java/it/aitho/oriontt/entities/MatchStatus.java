package it.aitho.oriontt.entities;



// i tre stati possibili di una partita
public enum MatchStatus {
    SCHEDULED,
    IN_PROGRESS,
    FINISHED,
    PENDING_CONFIRMATION,
    DISPUTED,
    CANCELLED
}
