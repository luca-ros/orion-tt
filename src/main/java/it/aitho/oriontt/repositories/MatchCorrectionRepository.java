package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.MatchCorrection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MatchCorrectionRepository extends JpaRepository<MatchCorrection, Long> {
    // storico di una partita, dalla correzione più recente
    List<MatchCorrection> findByMatchIdOrderByCreatedAtDesc(Long matchId);
}