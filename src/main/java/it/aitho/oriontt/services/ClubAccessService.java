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

    // le partite giocate nel mio club, più le mie anche se giocate altrove
    public List<Match> visibleMatches() {
        Long myId = currentAccount.id();
        Long playerId = playerRepository.findByAccountId(myId).map(Player::getId).orElse(null);   // un admin può non averlo
        return matchRepository.findByClubOrPlayer(myClubId(), playerId);   // un id null non trova niente
    }

    // tra queste partite, solo quelle che posso vedere
    // es. nel profilo di un compagno: non quelle che ha giocato nel suo club di prima
    public List<Match> onlyVisible(List<Match> matches) {
        if (currentAccount.isAppAdmin()) {
            return matches;
        }
        Long myId = currentAccount.id();
        Long myClubId = myClubId();   // letto una volta sola, non a ogni partita
        List<Match> result = new ArrayList<>();
        for (Match match : matches) {
            if (canSee(match, myId, myClubId)) {
                result.add(match);
            }
        }
        return result;
    }

    // ===== controlli su una cosa sola =====

    // 403 se il giocatore non è del mio club
    public void checkCanSeePlayer(Player player) {
        if (currentAccount.isAppAdmin() || visibleAccountIds().contains(player.getAccount().getId())) {
            return;
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Player of another club");
    }

    // 403 se la partita è di un altro club e io non c'entro
    public void checkCanSeeMatch(Match match) {
        if (currentAccount.isAppAdmin() || canSee(match, currentAccount.id(), myClubId())) {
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

    // il club di un account, da salvare nella partita che crea · null se non ne ha uno
    public Club clubOf(Long accountId) {
        return approvedMembership(accountId).map(ClubMembership::getClub).orElse(null);
    }

    // ===== metodi di supporto =====

    // id del mio club · null se non ne ho uno (o la richiesta è in attesa)
    private Long myClubId() {
        Club club = clubOf(currentAccount.id());
        return club == null ? null : club.getId();
    }

    // vedo una partita se è del mio club, se ci gioco, o se l'ho arbitrata (devo poter decidere una contestazione)
    private boolean canSee(Match match, Long myId, Long myClubId) {
        boolean sameClub = match.getClub() != null && match.getClub().getId().equals(myClubId);
        return sameClub || isMe(match.getPlayer1(), myId) || isMe(match.getPlayer2(), myId) || isMe(match.getClosedBy(), myId);
    }

    private boolean isMe(Player player, Long myId) {
        return player != null && player.getAccount().getId().equals(myId);
    }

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
