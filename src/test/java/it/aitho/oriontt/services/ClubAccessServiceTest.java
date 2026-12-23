package it.aitho.oriontt.services;

import it.aitho.oriontt.config.CurrentAccount;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.MatchRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// Regola da proteggere: ogni club vede solo i propri dati
@ExtendWith(MockitoExtension.class)
class ClubAccessServiceTest {

    private static final Long MY_ID = 10L;

    @Mock
    private CurrentAccount currentAccount;
    @Mock
    private ClubMembershipRepository clubMembershipRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private MatchRepository matchRepository;

    @InjectMocks
    private ClubAccessService clubAccessService;

    // Caso: compagno di club → nessun errore
    @Test
    void checkCanSeePlayer_sameClub_passes() {
        givenMyClubHas(20L);
        assertDoesNotThrow(() -> clubAccessService.checkCanSeePlayer(playerOf(20L)));
    }

    // Caso: giocatore di un altro club → 403
    @Test
    void checkCanSeePlayer_otherClub_throwsForbidden() {
        givenMyClubHas(20L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> clubAccessService.checkCanSeePlayer(playerOf(99L)));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    // Caso: richiesta ancora in attesa → non sono nel club, quindi 403
    @Test
    void checkCanSeePlayer_pendingRequest_throwsForbidden() {
        when(currentAccount.id()).thenReturn(MY_ID);
        ClubMembership pending = new ClubMembership();
        pending.setStatus(MembershipStatus.PENDING);
        when(clubMembershipRepository.findByAccountId(MY_ID)).thenReturn(Optional.of(pending));

        assertThrows(ResponseStatusException.class,
                () -> clubAccessService.checkCanSeePlayer(playerOf(20L)));
    }

    // Caso: membro semplice prova a fare una cosa da admin del club → 403
    @Test
    void requireClubAdmin_simpleMember_throwsForbidden() {
        ClubMembership member = new ClubMembership();
        member.setStatus(MembershipStatus.APPROVED);
        member.setRole(ClubRole.MEMBER);
        when(clubMembershipRepository.findByAccountId(MY_ID)).thenReturn(Optional.of(member));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> clubAccessService.requireClubAdmin(MY_ID));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    // ===== helper =====

    // sono membro approvato del club 1, insieme all'account mateId
    private void givenMyClubHas(Long mateId) {
        Club club = mock(Club.class);          // Club non ha setId: l'id lo dà il DB, qui lo fingo
        when(club.getId()).thenReturn(1L);

        ClubMembership mine = new ClubMembership();
        mine.setClub(club);
        mine.setStatus(MembershipStatus.APPROVED);

        ClubMembership mate = new ClubMembership();
        mate.setAccount(accountWithId(mateId));

        when(currentAccount.id()).thenReturn(MY_ID);
        when(clubMembershipRepository.findByAccountId(MY_ID)).thenReturn(Optional.of(mine));
        when(clubMembershipRepository.findByClubIdAndStatus(1L, MembershipStatus.APPROVED)).thenReturn(List.of(mate));
    }

    private Player playerOf(Long accountId) {
        Player player = new Player();
        player.setAccount(accountWithId(accountId));
        return player;
    }

    private Account accountWithId(Long id) {
        Account account = mock(Account.class);
        when(account.getId()).thenReturn(id);
        return account;
    }
}
