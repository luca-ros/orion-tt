package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Club;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClubRepository extends JpaRepository<Club, Long> {

    // SELECT ... ORDER BY name → elenco dei club in ordine alfabetico
    List<Club> findAllByOrderByNameAsc();
}