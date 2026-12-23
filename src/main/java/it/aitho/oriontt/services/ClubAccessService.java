package it.aitho.oriontt.services;

import it.aitho.oriontt.config.CurrentAccount;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.MatchRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Regola in UN solo punto: ogni club vede solo i propri dati
// Il club si ricava sempre dal token, mai da un valore mandato dal frontend
@Service
public class ClubAccessService {

    private final CurrentAccount currentAccount;
    private final ClubMembershipRepository clubMembershipRepository;
    private final PlayerRepository playerRepository;
    private final MatchRepository matchRepository;

    public ClubAccessService(CurrentAccount currentAccount, ClubMembershipRepository clubMembershipRepository,
                             PlayerRepository playerRepository, MatchRepository matchRepository) {
        this.currentAccount = currentAccount;
        this.clubMembershipRepository = clubMembershipRepository;
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
    }

    // ===== elenchi =====

    // i giocatori del mio club; senza club (o in attesa) vedo solo me stesso
    public List<Player> visiblePlayers() {
        return playerRepository.findByAccountIdIn(visibleAccountIds());
    }

    // le partite in cui gioca almeno uno dei giocatori che vedo
    public List<Match> visibleMatches() {
        List<Long> playerIds = new ArrayList<>();
        for (Player player : visiblePlayers()) {
            playerIds.add(player.getId());
        }
        if (playerIds.isEmpty()) {
            return List.of();   // admin senza giocatore e senza club: niente da cercare
        }
        return matchRepository.findByPlayer1IdInOrPlayer2IdIn(playerIds, playerIds);
    }

    // ===== controlli su una cosa sola =====

    // 403 se il giocatore non è del mio club
    public void checkCanSeePlayer(Player player) {
        if (currentAccount.isAppAdmin() || visibleAccountIds().contains(player.getAccount().getId())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Player of another club");
    }

    // 403 se nella partita non c'è nessun giocatore del mio club
    // chi l'ha arbitrata può sempre vederla: deve poter decidere una contestazione
    public void checkCanSeeMatch(Match match) {
        if (currentAccount.isAppAdmin()) {
            return;
        }
        List<Long> accountIds = visibleAccountIds();
        if (accountIds.contains(match.getPlayer1().getAccount().getId())
                || accountIds.contains(match.getPlayer2().getAccount().getId())) {
            return;
        }
        Player closedBy = match.getClosedBy();
        if (closedBy != null && closedBy.getAccount().getId().equals(currentAccount.id())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Match of another club");
    }

    // ===== il mio club =====

    // appartenenza approvata di un account · 403 se non ha un club
    public ClubMembership requireMember(Long accountId) {
        return approvedMembership(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only club members can do this"));
    }

    // come sopra, ma deve anche essere admin del suo club
    public ClubMembership requireClubAdmin(Long accountId) {
        return approvedMembership(accountId)
                .filter(m -> m.getRole() == ClubRole.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the club admin can do this"));
    }

    // ===== metodi di supporto =====

    // gli account che vedo: sempre me stesso, più i membri approvati del mio club
    private List<Long> visibleAccountIds() {
        Long myId = currentAccount.id();
        List<Long> result = new ArrayList<>();
        result.add(myId);

        ClubMembership mine = approvedMembership(myId).orElse(null);
        if (mine != null) {
            Long clubId = mine.getClub().getId();
            for (ClubMembership m : clubMembershipRepository.findByClubIdAndStatus(clubId, MembershipStatus.APPROVED)) {
                result.add(m.getAccount().getId());
            }
        }
        return result;
    }

    // PENDING non basta: chi è in attesa non è ancora nel club
    private Optional<ClubMembership> approvedMembership(Long accountId) {
        return clubMembershipRepository.findByAccountId(accountId)
                .filter(m -> m.getStatus() == MembershipStatus.APPROVED);
    }
}
