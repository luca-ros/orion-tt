package it.aitho.oriontt.entities;

// Gli eventi che generano una notifica
public enum NotificationType {
    ACCOUNT_REGISTERED,   // iscrizioni da approvare: non se ne creano più, restano quelle vecchie
    CLUB_JOIN_REQUESTED,  // richiesta di entrare → admin del club
    CLUB_JOIN_APPROVED,   // richiesta approvata → chi l'aveva fatta (solo informativa)
    CLUB_JOIN_REJECTED,   // richiesta rifiutata → chi l'aveva fatta (solo informativa)
    MATCH_TO_CONFIRM,     // partita da confermare → giocatore
    MATCH_DISPUTED        // partita contestata → arbitro o admin
}