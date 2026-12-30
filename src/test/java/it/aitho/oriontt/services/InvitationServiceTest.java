package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.InvitationRegisterRequestDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.ClubInvitationRepository;
import it.aitho.oriontt.repositories.ClubMembershipRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InvitationServiceTest {

    @Mock
    private ClubInvitationRepository invitationRepository;
    @Mock
    private ClubMembershipRepository clubMembershipRepository;
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private ClubAccessService clubAccessService;
    @Mock
    private EmailService emailService;
    @Mock
    private PasswordService passwordService;
    @Mock
    private AuthService authService;
    @Mock
    private NotificationService notificationService;

    private InvitationService invitationService;

    @BeforeEach
    void setUp() {
        invitationService = new InvitationService(invitationRepository, clubMembershipRepository, accountRepository,
                clubAccessService, new LinkTokenService(), emailService, passwordService, authService, notificationService);
    }

    // Caso: invito valido e stessa email → membro approvato subito, invito usato
    @Test
    void accept_sameEmail_joinsClub() {
        ClubInvitation invitation = invitationFor("marco@example.com");
        when(invitationRepository.findByTokenHash(anyString())).thenReturn(Optional.of(invitation));
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("marco@example.com")));
        when(clubMembershipRepository.findByAccountId(any())).thenReturn(Optional.empty());

        invitationService.accept("codice", 5L);

        // ArgumentCaptor: "cattura" l'oggetto passato a save, così posso controllarlo
        ArgumentCaptor<ClubMembership> saved = ArgumentCaptor.forClass(ClubMembership.class);
        verify(clubMembershipRepository).save(saved.capture());
        assertEquals(MembershipStatus.APPROVED, saved.getValue().getStatus());
        assertEquals(ClubRole.MEMBER, saved.getValue().getRole());
        assertNotNull(invitation.getAcceptedAt());
    }

    // Caso: link inoltrato a un'altra persona → 403 e nessuno entra
    @Test
    void accept_otherEmail_throwsForbidden() {
        when(invitationRepository.findByTokenHash(anyString())).thenReturn(Optional.of(invitationFor("marco@example.com")));
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("altro@example.com")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> invitationService.accept("codice", 5L));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(clubMembershipRepository, never()).save(any());
    }

    // Caso: ha già un club → 409
    @Test
    void accept_alreadyInAClub_throwsConflict() {
        ClubMembership other = new ClubMembership();
        other.setStatus(MembershipStatus.APPROVED);
        when(invitationRepository.findByTokenHash(anyString())).thenReturn(Optional.of(invitationFor("marco@example.com")));
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("marco@example.com")));
        when(clubMembershipRepository.findByAccountId(any())).thenReturn(Optional.of(other));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> invitationService.accept("codice", 5L));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    // Caso: l'email ha già un account con password → 409, il link non deve cambiargli la password
    @Test
    void register_accountExists_throwsConflict() {
        Account existing = accountWithEmail("marco@example.com");
        existing.setPasswordHash("hash");
        when(invitationRepository.findByTokenHash(anyString())).thenReturn(Optional.of(invitationFor("marco@example.com")));
        when(accountRepository.findByEmail("marco@example.com")).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> invitationService.register("codice", new InvitationRegisterRequestDTO()));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verifyNoInteractions(passwordService);
    }

    // Caso: invito trovato dall'email, senza link → membro approvato subito, invito usato
    @Test
    void acceptReceived_ownInvitation_joinsClub() {
        ClubInvitation invitation = invitationFor("marco@example.com");
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("marco@example.com")));
        when(invitationRepository.findById(9L)).thenReturn(Optional.of(invitation));
        when(clubMembershipRepository.findByAccountId(any())).thenReturn(Optional.empty());

        invitationService.acceptReceived(5L, 9L);

        ArgumentCaptor<ClubMembership> saved = ArgumentCaptor.forClass(ClubMembership.class);
        verify(clubMembershipRepository).save(saved.capture());
        assertEquals(MembershipStatus.APPROVED, saved.getValue().getStatus());
        assertNotNull(invitation.getAcceptedAt());
    }

    // Caso: id dell'invito di un'altra persona → 404 e nessuno entra
    @Test
    void acceptReceived_otherEmail_throwsNotFound() {
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("altro@example.com")));
        when(invitationRepository.findById(9L)).thenReturn(Optional.of(invitationFor("marco@example.com")));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> invitationService.acceptReceived(5L, 9L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(clubMembershipRepository, never()).save(any());
    }

    // Caso: invito scaduto → 404 e nessuno entra
    @Test
    void acceptReceived_expired_throwsNotFound() {
        ClubInvitation expired = invitationFor("marco@example.com");
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(accountRepository.findById(5L)).thenReturn(Optional.of(accountWithEmail("marco@example.com")));
        when(invitationRepository.findById(9L)).thenReturn(Optional.of(expired));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> invitationService.acceptReceived(5L, 9L));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(clubMembershipRepository, never()).save(any());
    }

    private ClubInvitation invitationFor(String email) {
        ClubInvitation invitation = new ClubInvitation();
        invitation.setClub(new Club());
        invitation.setEmail(email);
        invitation.setExpiresAt(LocalDateTime.now().plusDays(1));
        return invitation;
    }

    private Account accountWithEmail(String email) {
        Account account = new Account();
        account.setEmail(email);
        return account;
    }
}
