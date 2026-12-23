package it.aitho.oriontt.entities;

// Gli eventi che generano una notifica
public enum NotificationType {
    ACCOUNT_REGISTERED,   // nuova iscrizione → admin
    CLUB_JOIN_REQUESTED,  // richiesta di entrare → admin del club
    MATCH_TO_CONFIRM,     // partita da confermare → giocatore
    MATCH_DISPUTED        // partita contestata → arbitro o admin
}