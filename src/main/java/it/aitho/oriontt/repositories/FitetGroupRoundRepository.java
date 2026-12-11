package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.FitetGroupRound;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FitetGroupRoundRepository extends JpaRepository<FitetGroupRound, Long> {

    // SELECT * FROM fitet_group_rounds WHERE season_code = ? AND group_code = ? → tutto il calendario di un girone
    List<FitetGroupRound> findBySeasonCodeAndGroupCode(Integer seasonCode, Integer groupCode);
}
