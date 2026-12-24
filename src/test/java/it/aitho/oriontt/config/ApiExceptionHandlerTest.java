package it.aitho.oriontt.config;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiExceptionHandlerTest {

    // Caso: il DB rifiuta un doppione → 409 (non 500), senza dettagli del database nel JSON
    @Test
    void dataConflict_returns409() {
        ApiExceptionHandler handler = new ApiExceptionHandler();

        ResponseEntity<Map<String, Object>> response =
                handler.handleDataConflict(new DataIntegrityViolationException("Duplicate entry 'a@b.it'"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Data already changed, reload and try again", response.getBody().get("message"));
    }
}
