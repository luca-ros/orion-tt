package it.aitho.oriontt.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

// Errori del database che i Service non possono prevedere: senza questa class diventerebbero 500
// Vale per tutti i Controller. I ResponseStatusException (400, 403, 404...) non passano da qui
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    // DataIntegrityViolation: il DB rifiuta la riga, es. doppio clic che inserisce due volte lo stesso valore UNIQUE
    // ConcurrencyFailure: due richieste cambiano o cancellano la stessa riga nello stesso istante
    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    public ResponseEntity<Map<String, Object>> handleDataConflict(Exception e) {
        log.warn("Conflitto sui dati: {}", e.getMessage());   // il dettaglio resta nei log, non esce nel JSON

        // stessi campi degli altri errori di Spring: il frontend legge "message"
        Map<String, Object> body = Map.of(
                "status", HttpStatus.CONFLICT.value(),
                "error", "Conflict",
                "message", "Data already changed, reload and try again");
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }
}
