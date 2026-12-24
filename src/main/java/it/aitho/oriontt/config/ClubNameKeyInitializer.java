package it.aitho.oriontt.config;

import it.aitho.oriontt.entities.Club;
import it.aitho.oriontt.repositories.ClubRepository;
import it.aitho.oriontt.services.ClubName;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

// All'avvio riempie name_key nei club che non ce l'hanno: quelli creati prima della colonna, o a mano con l'SQL
@Component
public class ClubNameKeyInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(ClubNameKeyInitializer.class);

    private final ClubRepository clubRepository;

    public ClubNameKeyInitializer(ClubRepository clubRepository) {
        this.clubRepository = clubRepository;
    }

    @Override
    public void run(String... args) {
        for (Club club : clubRepository.findByNameKeyIsNull()) {
            String key = ClubName.key(club.getName(), club.getCity());

            // doppione già presente nel DB: non si blocca l'avvio, lo si segnala soltanto
            if (clubRepository.existsByNameKey(key)) {
                log.warn("Club duplicato da controllare: id {}, {}", club.getId(), club.getName());
                continue;
            }
            club.setNameKey(key);
            clubRepository.save(club);   // ha già un id → UPDATE
        }
    }
}
