package it.aitho.oriontt.services;

import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.AccountTokenRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordServiceTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private AccountTokenRepository accountTokenRepository;
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private EmailService emailService;
    @Mock
    private AuthService authService;
    @Mock
    private NotificationService notificationService;

    private final LinkTokenService linkTokenService = new LinkTokenService();   // vero: non tocca né DB né email
    private PasswordService passwordService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService(accountRepository, accountTokenRepository, playerRepository,
                passwordEncoder, linkTokenService, emailService, authService, notificationService);
    }

    // Caso: 72 lettere accentate = 144 byte → 400, invece dell'errore di BCrypt (500)
    @Test
    void activate_passwordOver72Bytes_badRequest() {
        Account account = pendingAccount();

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> passwordService.activate(account, "è".repeat(72)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verify(accountRepository, never()).save(any());
    }

    // Caso: link valido → account attivo, Player creato, link spento
    @Test
    void setPassword_validLink_activatesAccount() {
        Account account = pendingAccount();
        AccountToken row = tokenRow(account, LocalDateTime.now().plusHours(1));
        when(accountTokenRepository.findByTokenHash(linkTokenService.hash("codice"))).thenReturn(Optional.of(row));
        when(accountTokenRepository.findByAccountIdAndUsedAtIsNull(any())).thenReturn(List.of(row));
        when(playerRepository.findByAccountId(any())).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password-nuova")).thenReturn("hash");

        passwordService.setPassword("codice", "password-nuova");

        assertEquals(AccountStatus.APPROVED, account.getStatus());
        assertEquals("hash", account.getPasswordHash());   // mai la password in chiaro
        assertNotNull(row.getUsedAt());                    // non si può usare una seconda volta
        verify(playerRepository).save(any(Player.class));
    }

    // Caso: link scaduto → 400 e l'account non cambia
    @Test
    void setPassword_expiredLink_throwsBadRequest() {
        Account account = pendingAccount();
        AccountToken row = tokenRow(account, LocalDateTime.now().minusMinutes(1));
        when(accountTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(row));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> passwordService.setPassword("codice", "password-nuova"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(AccountStatus.PENDING, account.getStatus());
    }

    // Caso: link già usato → 400
    @Test
    void setPassword_usedLink_throwsBadRequest() {
        AccountToken row = tokenRow(pendingAccount(), LocalDateTime.now().plusHours(1));
        row.setUsedAt(LocalDateTime.now());
        when(accountTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(row));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> passwordService.setPassword("codice", "password-nuova"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    // Caso: email sconosciuta → nessun errore e nessuna email (non si deve capire che non esiste)
    @Test
    void requestLink_unknownEmail_doesNothing() {
        when(accountRepository.findByEmail("nessuno@example.com")).thenReturn(Optional.empty());

        passwordService.requestLink("Nessuno@example.com ");

        verifyNoInteractions(emailService);
    }

    private Account pendingAccount() {
        Account account = new Account();
        account.setRole(AccountRole.PLAYER);
        account.setStatus(AccountStatus.PENDING);
        return account;
    }

    private AccountToken tokenRow(Account account, LocalDateTime expiresAt) {
        AccountToken row = new AccountToken();
        row.setAccount(account);
        row.setExpiresAt(expiresAt);
        return row;
    }
}
