package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;


// gestisce la tabella matches: findById, findAll, save... sono già inclusi in JpaRepository
public interface MatchRepository extends JpaRepository<Match, Long> {

    // cerca le partite dove il giocatore è player1 OPPURE player2
    List<Match> findByPlayer1IdOrPlayer2Id(Long player1Id, Long player2Id);

    // le partite giocate in un club, più quelle di un giocatore anche se giocate altrove
    // (le sue gli servono sempre: es. una da confermare dopo aver cambiato club)
    @Query("select m from Match m where m.club.id = :clubId or m.player1.id = :playerId or m.player2.id = :playerId")
    List<Match> findByClubOrPlayer(@Param("clubId") Long clubId, @Param("playerId") Long playerId);

    // il club si chiude: le sue partite restano, senza più il collegamento
    // @Modifying = la query scrive (UPDATE), non legge
    @Modifying
    @Query("update Match m set m.club = null where m.club.id = :clubId")
    void detachClub(@Param("clubId") Long clubId);

    // tutte le partite in uno stato (es. le contestate, per l'admin dell'app)
    List<Match> findByStatus(MatchStatus status);

    // in attesa di conferma, chiuse prima di "limit"
    List<Match> findByStatusAndFinishedAtBefore(MatchStatus status, LocalDateTime limit);

    // in attesa di conferma, chiuse prima di "limit" e senza promemoria già mandato
    List<Match> findByStatusAndReminderSentAtIsNullAndFinishedAtBefore(MatchStatus status, LocalDateTime limit);

    // contestate, ancora all'arbitro, aperte prima di "limit"
    List<Match> findByStatusAndEscalatedToAdminFalseAndDisputedAtBefore(MatchStatus status, LocalDateTime limit);
}