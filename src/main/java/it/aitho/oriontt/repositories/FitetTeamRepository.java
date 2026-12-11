package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.FitetTeam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// <FitetTeam, Long> → Entity gestita + tipo della sua @Id
public interface FitetTeamRepository extends JpaRepository<FitetTeam, Long> {

    // SELECT * FROM fitet_teams WHERE athlete_id = ?
    Optional<FitetTeam> findByAthleteId(String athleteId);
}
