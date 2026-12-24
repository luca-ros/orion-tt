package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.ClubMembership;
import it.aitho.oriontt.entities.ClubRole;
import it.aitho.oriontt.entities.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClubMembershipRepository extends JpaRepository<ClubMembership, Long> {

    // il club di un account (Optional: può non averne nessuno)
    Optional<ClubMembership> findByAccountId(Long accountId);

    // i membri (APPROVED) o le richieste in attesa (PENDING) di UN club
    List<ClubMembership> findByClubIdAndStatus(Long clubId, MembershipStatus status);

    // quanti ADMIN (o MEMBER) ha un club → serve per non restare senza admin
    long countByClubIdAndRole(Long clubId, ClubRole role);

    // quanti membri (APPROVED) o richieste (PENDING) ha un club → serve per capire se sono rimasto solo
    long countByClubIdAndStatus(Long clubId, MembershipStatus status);

    // le appartenenze con quel ruolo in UN club → serve per trovare i suoi admin
    List<ClubMembership> findByClubIdAndRole(Long clubId, ClubRole role);
}