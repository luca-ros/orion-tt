package it.aitho.oriontt.entities;

// tipo di correzione dell'admin su una partita (salvato in match_corrections.type)
public enum CorrectionType {
    SETS,      // corregge i punteggi → il vincitore si RICALCOLA
    WINNER,    // assegna il vincitore per ritiro o tavolino
    CANCEL     // annulla la partita
}