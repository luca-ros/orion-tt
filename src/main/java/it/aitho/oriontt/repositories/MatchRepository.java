package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;


// gestisce la tabella matches: findById, findAll, save... sono già inclusi in JpaRepository
public interface MatchRepository extends JpaRepository<Match, Long> {

    // cerca le partite dove il giocatore è player1 OPPURE player2
    List<Match> findByPlayer1IdOrPlayer2Id(Long player1Id, Long player2Id);

    // le partite in cui gioca almeno uno di questi giocatori → serve per le partite del club
    List<Match> findByPlayer1IdInOrPlayer2IdIn(Collection<Long> player1Ids, Collection<Long> player2Ids);

    // tutte le partite in uno stato (es. le contestate, per l'admin dell'app)
    List<Match> findByStatus(MatchStatus status);

    // in attesa di conferma, chiuse prima di "limit"
    List<Match> findByStatusAndFinishedAtBefore(MatchStatus status, LocalDateTime limit);

    // in attesa di conferma, chiuse prima di "limit" e senza promemoria già mandato
    List<Match> findByStatusAndReminderSentAtIsNullAndFinishedAtBefore(MatchStatus status, LocalDateTime limit);

    // contestate, ancora all'arbitro, aperte prima di "limit"
    List<Match> findByStatusAndEscalatedToAdminFalseAndDisputedAtBefore(MatchStatus status, LocalDateTime limit);
}