package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.FitetRanking;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FitetRankingRepository extends JpaRepository<FitetRanking, Long> {

    Optional<FitetRanking> findByAthleteId(String  athleteId);
}
