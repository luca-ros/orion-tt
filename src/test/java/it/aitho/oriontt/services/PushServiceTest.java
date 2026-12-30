package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.PushSubscriptionRequestDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.PushSubscription;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.PushSubscriptionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PushServiceTest {

    private static final Long ACCOUNT_ID = 10L;
    private static final String ENDPOINT = "https://fcm.googleapis.com/fcm/send/abc";

    @Mock
    private PushSubscriptionRepository subscriptionRepository;
    @Mock
    private AccountRepository accountRepository;

    @InjectMocks
    private PushService pushService;

    // helper: una richiesta con chiavi valide
    private PushSubscriptionRequestDTO getRequestMock(String endpoint) throws Exception {
        PushSubscriptionRequestDTO request = new PushSubscriptionRequestDTO();
        request.setEndpoint(endpoint);
        request.setP256dh(WebPushCryptoTest.validP256dh());
        request.setAuth(WebPushCryptoTest.validAuth());
        return request;
    }

    // Caso: indirizzi veri di Google, Apple, Mozilla e Microsoft → accettati
    @ParameterizedTest
    @ValueSource(strings = {ENDPOINT, "https://web.push.apple.com/abc",
            "https://updates.push.services.mozilla.com/wpush/v2/abc", "https://db5p.notify.windows.com/w/?token=abc"})
    void isAllowedEndpoint_realServices_returnsTrue(String endpoint) {
        assertTrue(PushService.isAllowedEndpoint(endpoint));
    }

    // Caso: qualsiasi altro indirizzo → rifiutato, così il backend non chiama siti scelti da altri
    @ParameterizedTest
    @ValueSource(strings = {"http://fcm.googleapis.com/abc", "https://localhost/abc", "https://db:3306/",
            "https://web.push.apple.com.sito.it/abc", "https://fcm.googleapis.com:8443/abc",
            "https://utente@fcm.googleapis.com/abc", "non un indirizzo"})
    void isAllowedEndpoint_otherAddresses_returnsFalse(String endpoint) {
        assertFalse(PushService.isAllowedEndpoint(endpoint));
    }

    // Caso: indirizzo non accettato → 400 e niente salvato
    @Test
    void subscribe_wrongEndpoint_throwsBadRequest() throws Exception {
        PushSubscriptionRequestDTO request = getRequestMock("https://localhost/abc");

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> pushService.subscribe(ACCOUNT_ID, request));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        verify(subscriptionRepository, never()).save(any());
    }

    // Caso: telefono già salvato per un altro account → cambia proprietario, non si crea un doppione
    @Test
    void subscribe_knownPhone_changesOwner() throws Exception {
        Account newOwner = new Account();
        PushSubscription existing = new PushSubscription();
        existing.setAccount(new Account());
        when(accountRepository.findById(ACCOUNT_ID)).thenReturn(Optional.of(newOwner));
        when(subscriptionRepository.findByEndpoint(ENDPOINT)).thenReturn(Optional.of(existing));

        pushService.subscribe(ACCOUNT_ID, getRequestMock(ENDPOINT));

        assertSame(newOwner, existing.getAccount());
        verify(subscriptionRepository).save(existing);
    }

    // Caso: il telefono non è dell'account loggato → non si cancella niente
    @Test
    void unsubscribe_phoneOfAnotherAccount_deletesNothing() {
        when(subscriptionRepository.findByEndpointAndAccountId(ENDPOINT, ACCOUNT_ID)).thenReturn(Optional.empty());

        pushService.unsubscribe(ACCOUNT_ID, ENDPOINT);

        verify(subscriptionRepository, never()).delete(any());
    }

    // Caso: virgolette, barre e a capo in un nome → il JSON resta valido
    @Test
    void toJson_specialCharacters_areEscaped() {
        PushEvent event = new PushEvent(ACCOUNT_ID, "Club \"A\"", "uno\\due\ntre", "/?club", "tag");

        assertEquals("{\"title\":\"Club \\\"A\\\"\",\"body\":\"uno\\\\due tre\",\"url\":\"/?club\",\"tag\":\"tag\"}",
                PushService.toJson(event));
    }
}
