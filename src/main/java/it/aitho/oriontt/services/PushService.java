package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.PushSubscriptionRequestDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.PushSubscription;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.PushSubscriptionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Notifiche push: salva i telefoni e manda gli avvisi
// Se la chiave privata manca (es. in locale) l'invio è spento e tutto il resto funziona come prima
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);

    // i soli servizi a cui il backend può scrivere: Google, Apple, Mozilla, Microsoft
    // l'indirizzo arriva dal browser: senza questo controllo qualcuno potrebbe farci chiamare un sito qualsiasi
    private static final List<String> ALLOWED_HOSTS = List.of(
            "fcm.googleapis.com", ".push.apple.com", ".push.services.mozilla.com", ".notify.windows.com");

    private static final String TTL_SECONDS = "86400";   // telefono spento: ci riprovano per 24 ore

    private final PushSubscriptionRepository subscriptionRepository;
    private final AccountRepository accountRepository;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    // l'invio lavora a parte: chi chiude una partita non aspetta la risposta di Google
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @Value("${app.push.public-key}")
    private String publicKey;

    @Value("${app.push.private-key}")
    private String privateKey;

    @Value("${app.push.subject}")
    private String subject;

    public PushService(PushSubscriptionRepository subscriptionRepository, AccountRepository accountRepository) {
        this.subscriptionRepository = subscriptionRepository;
        this.accountRepository = accountRepository;
    }

    private boolean isEnabled() {
        return publicKey != null && !publicKey.isBlank() && privateKey != null && !privateKey.isBlank();
    }

    // null = push spente: il frontend lo sa e non prova ad attivarle
    public String getPublicKey() {
        return isEnabled() ? publicKey : null;
    }

    // ===== telefoni =====

    @Transactional
    public void subscribe(Long accountId, PushSubscriptionRequestDTO request) {

        // blocco 1: 400 se l'indirizzo o le chiavi non sono quelli di un vero servizio push
        if (!isAllowedEndpoint(request.getEndpoint())
                || !WebPushCrypto.areValidKeys(request.getP256dh(), request.getAuth())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid push subscription");
        }

        // blocco 2: chi è? 404 se l'account non esiste più
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // blocco 3: telefono già salvato → si aggiorna (anche il proprietario, se ora ci entra un altro)
        PushSubscription subscription = subscriptionRepository.findByEndpoint(request.getEndpoint())
                .orElseGet(PushSubscription::new);
        subscription.setAccount(account);
        subscription.setEndpoint(request.getEndpoint());
        subscription.setP256dh(request.getP256dh());
        subscription.setAuth(request.getAuth());
        if (subscription.getCreatedAt() == null) {
            subscription.setCreatedAt(LocalDateTime.now());
        }
        subscriptionRepository.save(subscription);   // senza id → INSERT, con id → UPDATE
    }

    // spegne un telefono, solo se è dell'account loggato (se non c'è, è già spento: nessun errore)
    @Transactional
    public void unsubscribe(Long accountId, String endpoint) {
        subscriptionRepository.findByEndpointAndAccountId(endpoint, accountId)
                .ifPresent(subscriptionRepository::delete);
    }

    static boolean isAllowedEndpoint(String endpoint) {
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();
            if (!"https".equals(uri.getScheme()) || host == null || uri.getUserInfo() != null
                    || (uri.getPort() != -1 && uri.getPort() != 443)) {
                return false;
            }
            // ".push.apple.com" vale per web.push.apple.com, ma non per falsopush.apple.com.sito.it
            return ALLOWED_HOSTS.stream()
                    .anyMatch(allowed -> allowed.startsWith(".") ? host.endsWith(allowed) : host.equals(allowed));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ===== invio =====

    // Spring lo chiama DOPO che la transazione è riuscita: se il salvataggio fallisce, non parte nessun avviso
    // fallbackExecution = true: funziona anche se non c'è una transazione
    @TransactionalEventListener(fallbackExecution = true)
    public void onPushEvent(PushEvent event) {
        if (!isEnabled()) {
            log.info("[PUSH disattivata] account {} - {}: {}", event.accountId(), event.title(), event.body());
            return;
        }
        executor.submit(() -> sendToAccount(event));
    }

    private void sendToAccount(PushEvent event) {
        try {
            String json = toJson(event);
            for (PushSubscription subscription : subscriptionRepository.findByAccountId(event.accountId())) {
                send(subscription, json);
            }
        } catch (RuntimeException e) {
            log.error("[PUSH] account {}: {}", event.accountId(), e.toString());
        }
    }

    // un errore su un telefono non ferma gli altri: si scrive nei log e si va avanti
    private void send(PushSubscription subscription, String json) {
        try {
            URI uri = URI.create(subscription.getEndpoint());
            String audience = uri.getScheme() + "://" + uri.getHost();
            long expiresAt = Instant.now().plus(Duration.ofHours(12)).getEpochSecond();
            String jwt = WebPushCrypto.createJwt(audience, subject, expiresAt, privateKey);

            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "vapid t=" + jwt + ", k=" + publicKey)
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", TTL_SECONDS)
                    .header("Urgency", "high")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(
                            WebPushCrypto.encrypt(json, subscription.getP256dh(), subscription.getAuth())))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status == 404 || status == 410) {
                // app disinstallata o permesso tolto: quel telefono non esiste più
                subscriptionRepository.deleteById(subscription.getId());
                log.info("[PUSH] telefono {} non più valido, rimosso", subscription.getId());
            } else if (status >= 300) {
                log.warn("[PUSH] telefono {}: risposta {} {}", subscription.getId(), status, response.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("[PUSH] telefono {}: {}", subscription.getId(), e.toString());
        }
    }

    // JSON letto dal service worker del frontend (public/sw.js)
    static String toJson(PushEvent event) {
        return "{\"title\":" + quote(event.title()) + ",\"body\":" + quote(event.body())
                + ",\"url\":" + quote(event.path()) + ",\"tag\":" + quote(event.tag()) + "}";
    }

    // testo fra virgolette con i caratteri speciali protetti: un nome può contenere " oppure \
    private static String quote(String text) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                result.append('\\').append(c);
            } else if (c < 0x20) {
                result.append(' ');   // a capo e simili diventano uno spazio
            } else {
                result.append(c);
            }
        }
        return result.append('"').toString();
    }
}
