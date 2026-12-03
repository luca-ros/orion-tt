package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;


// gestisce la tabella matches: findById, findAll, save... sono già inclusi in JpaRepository
public interface MatchRepository extends JpaRepository<Match, Long> {

    // cerca le partite dove il giocatore è player1 OPPURE player2
    List<Match> findByPlayer1IdOrPlayer2Id(Long player1Id, Long player2Id);
    // in attesa di conferma, chiuse prima di "limit"
    List<Match> findByStatusAndFinishedAtBefore(MatchStatus status, LocalDateTime limit);

    // contestate, ancora all'arbitro, aperte prima di "limit"
    List<Match> findByStatusAndEscalatedToAdminFalseAndDisputedAtBefore(MatchStatus status, LocalDateTime limit);
}