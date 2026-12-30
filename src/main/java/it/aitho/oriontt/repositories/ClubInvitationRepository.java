package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.ClubInvitation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ClubInvitationRepository extends JpaRepository<ClubInvitation, Long> {

    Optional<ClubInvitation> findByTokenHash(String tokenHash);

    // inviti non ancora accettati di UN club, dal più recente
    List<ClubInvitation> findByClubIdAndAcceptedAtIsNullOrderByCreatedAtDesc(Long clubId);

    // inviti aperti di quel club per la stessa email → si sostituiscono
    List<ClubInvitation> findByClubIdAndEmailAndAcceptedAtIsNull(Long clubId, String email);

    // inviti ancora validi per una email, di qualsiasi club, dal più recente
    List<ClubInvitation> findByEmailAndAcceptedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(String email, LocalDateTime now);

    // cancella TUTTI gli inviti di un club, anche quelli già accettati → serve quando il club si chiude
    void deleteByClubId(Long clubId);

    // cerca per id E per club: l'invito di un altro club non viene trovato
    Optional<ClubInvitation> findByIdAndClubIdAndAcceptedAtIsNull(Long id, Long clubId);
}
