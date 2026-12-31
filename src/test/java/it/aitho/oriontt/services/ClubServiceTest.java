package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.ClubListItemDTO;
import it.aitho.oriontt.dto.CreateClubRequestDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubInvitationRepository;
import it.aitho.oriontt.repositories.ClubMemberCount;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import it.aitho.oriontt.repositories.ClubRepository;
import it.aitho.oriontt.repositories.MatchRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClubServiceTest {

    @Mock
    private ClubRepository clubRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private ClubMembershipRepository clubMembershipRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ClubAccessService clubAccessService;
    @Mock
    private ClubInvitationRepository clubInvitationRepository;
    @Mock
    private MatchRepository matchRepository;

    @InjectMocks
    private ClubService clubService;

    // Caso: elenco dei club → ognuno col suo numero di membri, 0 se non compare nel conteggio
    @Test
    void getClubs_returnsMemberCountForEachClub() {
        Club full = mock(Club.class);    // Club non ha setId: l'id lo dà il DB, qui lo fingo
        Club empty = mock(Club.class);
        when(full.getId()).thenReturn(1L);
        when(empty.getId()).thenReturn(2L);
        ClubMemberCount count = mock(ClubMemberCount.class);
        when(count.getClubId()).thenReturn(1L);
        when(count.getMembers()).thenReturn(13L);
        when(clubRepository.findAllByOrderByNameAsc()).thenReturn(List.of(full, empty));
        when(clubMembershipRepository.countMembersByClub(MembershipStatus.APPROVED)).thenReturn(List.of(count));

        List<ClubListItemDTO> clubs = clubService.getClubs();

        assertEquals(13L, clubs.get(0).getMembers());
        assertEquals(0L, clubs.get(1).getMembers());
    }

    // Caso: unico membro → il club si chiude, chi era in attesa viene avvisato
    @Test
    void leaveClub_onlyMember_closesClub() {
        ClubMembership mine = getMembershipMock(ClubRole.ADMIN, MembershipStatus.APPROVED);
        ClubMembership request = getMembershipMock(ClubRole.MEMBER, MembershipStatus.PENDING);
        when(clubMembershipRepository.findByAccountId(1L)).thenReturn(Optional.of(mine));
        when(clubMembershipRepository.countByClubIdAndStatus(any(), eq(MembershipStatus.APPROVED))).thenReturn(1L);
        when(clubMembershipRepository.findByClubIdAndStatus(any(), eq(MembershipStatus.PENDING))).thenReturn(List.of(request));

        clubService.leaveClub(1L);

        verify(notificationService).notifyClubJoinRejected(request.getAccount(), mine.getClub());
        verify(clubMembershipRepository).delete(request);
        verify(clubInvitationRepository).deleteByClubId(any());
        verify(matchRepository).detachClub(any());   // le partite restano, senza club
        verify(clubMembershipRepository).delete(mine);
        verify(clubRepository).delete(mine.getClub());
    }

    // Caso: unico admin ma con altri membri → 409, il club resta
    @Test
    void leaveClub_lastAdminWithMembers_conflict() {
        ClubMembership mine = getMembershipMock(ClubRole.ADMIN, MembershipStatus.APPROVED);
        when(clubMembershipRepository.findByAccountId(1L)).thenReturn(Optional.of(mine));
        when(clubMembershipRepository.countByClubIdAndStatus(any(), eq(MembershipStatus.APPROVED))).thenReturn(2L);
        when(clubMembershipRepository.countByClubIdAndRole(any(), eq(ClubRole.ADMIN))).thenReturn(1L);

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> clubService.leaveClub(1L));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(clubRepository, never()).delete(any());
    }

    // Caso: chi è ancora in attesa ritira solo la sua richiesta, il club resta
    @Test
    void leaveClub_pendingRequest_keepsClub() {
        ClubMembership mine = getMembershipMock(ClubRole.MEMBER, MembershipStatus.PENDING);
        when(clubMembershipRepository.findByAccountId(1L)).thenReturn(Optional.of(mine));

        clubService.leaveClub(1L);

        verify(clubMembershipRepository).delete(mine);
        verify(clubRepository, never()).delete(any());
    }

    // Caso: stesso nome scritto in un altro modo → 409, nessun salvataggio
    @Test
    void createClub_sameNameWithAcronym_conflict() {
        when(accountRepository.findById(1L)).thenReturn(Optional.of(new Account()));
        when(clubMembershipRepository.findByAccountId(1L)).thenReturn(Optional.empty());
        when(clubRepository.existsByNameKey("pongistica messina|messina")).thenReturn(true);
        CreateClubRequestDTO request = getRequestMock("A.S.D. Pongistica-Messina", "Messina");

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> clubService.createClub(1L, request));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(clubRepository, never()).saveAndFlush(any());
    }

    // Caso: l'admin corregge il nome e nessun altro club ce l'ha → salvato
    @Test
    void updateMyClub_freeName_savesClub() {
        ClubMembership admin = getMembershipMock(ClubRole.ADMIN, MembershipStatus.APPROVED);
        when(clubAccessService.requireClubAdmin(1L)).thenReturn(admin);
        when(clubRepository.existsByNameKey("pongistica messina special|messina")).thenReturn(false);
        when(clubRepository.saveAndFlush(any(Club.class))).thenAnswer(call -> call.getArgument(0));

        clubService.updateMyClub(1L, getRequestMock("Pongistica Messina Special", "Messina"));

        assertEquals("Pongistica Messina Special", admin.getClub().getName());
        assertEquals("pongistica messina special|messina", admin.getClub().getNameKey());
    }

    // Caso: il nome nuovo è già di un altro club → 409, il club non cambia
    @Test
    void updateMyClub_nameOfAnotherClub_conflict() {
        ClubMembership admin = getMembershipMock(ClubRole.ADMIN, MembershipStatus.APPROVED);
        when(clubAccessService.requireClubAdmin(1L)).thenReturn(admin);
        when(clubRepository.existsByNameKey("astra|messina")).thenReturn(true);
        CreateClubRequestDTO request = getRequestMock("A.S.D. Astra", "Messina");

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> clubService.updateMyClub(1L, request));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(clubRepository, never()).saveAndFlush(any());
    }

    // Caso: cambia solo la scrittura del proprio nome (stesso nome pulito) → non è un doppione di sé stesso
    @Test
    void updateMyClub_sameCleanName_savesClub() {
        ClubMembership admin = getMembershipMock(ClubRole.ADMIN, MembershipStatus.APPROVED);
        admin.getClub().setNameKey("astra|messina");
        when(clubAccessService.requireClubAdmin(1L)).thenReturn(admin);
        when(clubRepository.saveAndFlush(any(Club.class))).thenAnswer(call -> call.getArgument(0));

        clubService.updateMyClub(1L, getRequestMock("A.S.D. Astra", "Messina"));

        assertEquals("A.S.D. Astra", admin.getClub().getName());
        verify(clubRepository, never()).existsByNameKey(any());
    }

    // helper: i dati scritti dall'utente nel form
    private CreateClubRequestDTO getRequestMock(String name, String city) {
        CreateClubRequestDTO request = new CreateClubRequestDTO();
        request.setName(name);
        request.setCity(city);
        return request;
    }

    // helper: un'appartenenza finta, ogni volta con un account diverso
    private ClubMembership getMembershipMock(ClubRole role, MembershipStatus status) {
        ClubMembership membership = new ClubMembership();
        membership.setAccount(new Account());
        membership.setClub(new Club());
        membership.setRole(role);
        membership.setStatus(status);
        return membership;
    }
}
