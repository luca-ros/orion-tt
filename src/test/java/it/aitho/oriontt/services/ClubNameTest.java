package it.aitho.oriontt.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClubNameTest {

    // Caso: cambiano solo sigle, punti, trattini, accenti e maiuscole → stesso club
    @Test
    void key_sameClubWrittenDifferently_isEqual() {
        assertEquals("pongistica messina|messina", ClubName.key("A.S.D. Pongistica-Messina", "Messina"));
        assertEquals(ClubName.key("Pongistica Messina", "messina "), ClubName.key("ASD PONGISTICA MESSINA", "Messina"));
    }

    // Caso: nome con una variante o altra città → club diversi, si possono creare entrambi
    @Test
    void key_differentClubs_isDifferent() {
        String messina = ClubName.key("Pongistica Messina", "Messina");
        assertNotEquals(messina, ClubName.key("Pongistica Messina Special", "Messina"));
        assertNotEquals(messina, ClubName.key("Pongistica Messina", "Catania"));
        assertNotEquals(ClubName.key("TT Catania", "Catania"), ClubName.key("Pol. Catania", "Catania"));
    }

    // Caso: nome fatto solo di sigle → non diventa vuoto
    @Test
    void key_onlyAcronyms_isNotEmpty() {
        assertEquals("asd|messina", ClubName.key("A.S.D.", "Messina"));
    }
}
