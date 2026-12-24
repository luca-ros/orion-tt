package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Club;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClubRepository extends JpaRepository<Club, Long> {

    // SELECT ... ORDER BY name → elenco dei club in ordine alfabetico
    List<Club> findAllByOrderByNameAsc();

    // esiste già lo stesso club nella stessa città? (nome e città puliti, vedi ClubName)
    boolean existsByNameKey(String nameKey);

    // club senza il nome pulito → li sistema ClubNameKeyInitializer all'avvio
    List<Club> findByNameKeyIsNull();
}