package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.FitetRanking;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.FitetRankingRepository;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FitetService {

    // ===== CAMPI =====
    private static final String BASE_URL = "http://archivio.fitet.org/";                       // solo HTTP, l'HTTPS non funziona
    private static final DateTimeFormatter FITET_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy"); // formato date FITeT: 29/11/2026
    private static final Pattern ATHLETE_ID = Pattern.compile("ATLETA=(\\d+)");                // "ATLETA=" seguito da sole cifre
    private static final int REFRESH_COOLDOWN_DAYS = 15; // un aggiornamento FITeT ogni 15 giorni per giocatore

    private final AccountRepository accountRepository;
    private final FitetRankingRepository fitetRankingRepository;

    // ===== COSTRUTTORE: Spring inietta i Repository =====
    public FitetService(AccountRepository accountRepository, FitetRankingRepository fitetRankingRepository) {
        this.accountRepository = accountRepository;
        this.fitetRankingRepository = fitetRankingRepository;
    }

    // POST /api/fitet/me/refresh → va alla FITeT, legge la classifica e la salva nel DB
    public FitetRankingResponseDTO refreshMyRanking(Long accountId) {

        // 1. 404 se l'account non esiste
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // 2. 400 se il giocatore non ha ancora inserito la tessera
        String cardNumber = account.getFitetCardNumber();
        if (cardNumber == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No FITeT card registered");
        }

        if (account.getFitetAthleteId() != null) {
            Optional<FitetRanking> existing = fitetRankingRepository.findByAthleteId(account.getFitetAthleteId());
            if (existing.isPresent()) {
                LocalDateTime nextRefresh = existing.get().getLastUpdate().plusDays(REFRESH_COOLDOWN_DAYS);
                if (LocalDateTime.now().isBefore(nextRefresh)) {
                    throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                            "Next FITeT refresh available on " + nextRefresh.toLocalDate());
                }
            }
        }

        try {
            // 3. ID ATLETA: se non è salvato, lo cerca con la tessera (chiamata 1) e lo salva nell'Account
            //    → dalla volta dopo questa chiamata si salta
            String athleteId = account.getFitetAthleteId();
            if (athleteId == null) {
                athleteId = findAthleteId(cardNumber);
                account.setFitetAthleteId(athleteId);
                accountRepository.save(account);
                pause(2000); // pausa tra le due chiamate, per non "martellare" la FITeT
            }

            // 4. Chiamata 2: pagina dettaglio → storico classifica (#fragment-4)
            Document detail = fetch(Jsoup.connect(BASE_URL + "scheda_dettaglio_atleta.php?ATLETA=" + athleteId)
                    .method(Connection.Method.GET));

            // salta l'intestazione e prende la PRIMA riga = rilevazione più recente
            Element latestRow = detail.select("#fragment-4 tr").stream()
                    .skip(1)
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No FITeT ranking found"));
            Elements td = latestRow.select("td"); // celle: data | posizione | punti | categoria

            // 5. Aggiorna la riga esistente, oppure ne crea una nuova
            FitetRanking ranking = fitetRankingRepository.findByAthleteId(athleteId)
                    .orElse(new FitetRanking());

            ranking.setAthleteId(athleteId);
            ranking.setRankingDate(LocalDate.parse(td.get(0).text(), FITET_DATE)); // "29/11/2026" → LocalDate
            ranking.setPosition(toInt(td.get(1).text()));                          // può essere vuota → null
            ranking.setPoints(toInt(td.get(2).text()));
            ranking.setCategory(td.get(3).text());
            ranking.setLastUpdate(LocalDateTime.now());                            // quando l'abbiamo letta NOI

            FitetRanking saved = fitetRankingRepository.save(ranking);

            // 6. Restituisce il DTO
            return toDTO(saved);

        } catch (IOException e) {
            // 502 se il sito FITeT non risponde o va in errore
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Error contacting FITeT", e);

        } catch (RuntimeException e) {
            // i nostri errori (400, 404) passano invariati
            if (e instanceof ResponseStatusException rse) throw rse;
            // tutto il resto (numero o data illeggibili, cella mancante...) = pagina FITeT diversa dal previsto → 502
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unexpected FITeT format", e);
        }
    }

    // GET /api/fitet/me → legge SOLO dal DB, nessuna chiamata alla FITeT
    public FitetRankingResponseDTO getMyRanking(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        // nessun ID atleta = nessun refresh ancora fatto
        if (account.getFitetAthleteId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No FITeT data yet");
        }

        FitetRanking ranking = fitetRankingRepository.findByAthleteId(account.getFitetAthleteId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No FITeT data yet"));

        return toDTO(ranking);
    }

    // ===== METHOD PRIVATE DI SUPPORTO =====

    // Chiamata 1: ricerca per tessera → restituisce l'ID ATLETA (es. "833999")
    private String findAthleteId(String cardNumber) throws IOException {
        Document search = fetch(Jsoup.connect(BASE_URL + "corpo.php")
                .data("group1", "two")      // "two" = cerca per numero tessera
                .data("tess", cardNumber)
                .data("Submit1", "cerca")
                .method(Connection.Method.POST));

        // primo link che contiene "ATLETA=" → es. scheda.php?ATLETA=833999
        Element link = search.selectFirst("a[href*=ATLETA=]");
        if (link == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "FITeT card not found");
        }

        // prende SOLO le cifre dopo "ATLETA=" (se nel link ci fosse "&ALTRO=..." resta fuori)
        Matcher matcher = ATHLETE_ID.matcher(link.attr("href"));
        if (!matcher.find()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unexpected FITeT format");
        }
        return matcher.group(1); // group(1) = quello che sta tra le parentesi della regex → "833999"
    }

    // Entity → DTO (l'id interno non viene esposto)
    private FitetRankingResponseDTO toDTO(FitetRanking ranking) {
        return new FitetRankingResponseDTO(
                ranking.getAthleteId(),
                ranking.getPoints(),
                ranking.getPosition(),
                ranking.getCategory(),
                ranking.getLastUpdate(),
                ranking.getRankingDate());
    }

    // esegue la chiamata forzando la codifica windows-1252 (altrimenti gli accenti escono rotti)
    private Document fetch(Connection connection) throws IOException {
        Connection.Response response = connection
                .userAgent("Mozilla/5.0")
                .timeout(10_000)
                .execute();
        response.charset("windows-1252");
        return response.parse();
    }

    // testo → Integer; se vuoto restituisce null (non 0)
    private Integer toInt(String value) {
        return (value == null || value.isBlank()) ? null : Integer.valueOf(value.trim());
    }

    // ferma il thread per i millisecondi indicati
    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // ripristina il flag di interruzione
        }
    }
}