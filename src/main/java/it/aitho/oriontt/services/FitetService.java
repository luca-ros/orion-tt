package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import it.aitho.oriontt.dto.fitet.FitetTeamDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.FitetRanking;
import it.aitho.oriontt.entities.FitetTeam;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.FitetRankingRepository;
import it.aitho.oriontt.repositories.FitetTeamRepository;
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
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class FitetService {

    // ===== CAMPI =====
    private static final String BASE_URL = "http://archivio.fitet.org/";                       // solo HTTP, l'HTTPS non funziona
    private static final String PORTAL_URL = "https://portale.fitet.org/risultati/archivio/";  // portale risultati: classifiche dei gironi (HTTPS)
    private static final DateTimeFormatter FITET_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy"); // formato date FITeT: 29/11/2026
    private static final Pattern ATHLETE_ID = Pattern.compile("ATLETA=(\\d+)");                // "ATLETA=" seguito da sole cifre
    private static final int REFRESH_COOLDOWN_DAYS = 15; // un aggiornamento FITeT ogni 15 giorni per giocatore

    private final AccountRepository accountRepository;
    private final FitetRankingRepository fitetRankingRepository;
    private final FitetTeamRepository fitetTeamRepository;

    // ===== COSTRUTTORE: Spring inietta i Repository =====
    public FitetService(AccountRepository accountRepository, FitetRankingRepository fitetRankingRepository,
                        FitetTeamRepository fitetTeamRepository) {
        this.accountRepository = accountRepository;
        this.fitetRankingRepository = fitetRankingRepository;
        this.fitetTeamRepository = fitetTeamRepository;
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

        // 2b. 429 se l'ultimo aggiornamento è di meno di 15 giorni fa → nessuna chiamata alla FITeT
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

            // 4. Chiamata 2: pagina dettaglio. Da QUESTA sola pagina leggiamo classifica + precedente + squadra
            Document detail = fetch(Jsoup.connect(BASE_URL + "scheda_dettaglio_atleta.php?ATLETA=" + athleteId)
                    .method(Connection.Method.GET));

            // 5. Storico classifica (#fragment-4): salta l'intestazione; 1ª riga = attuale, 2ª riga = precedente
            List<Element> rankingRows = detail.select("#fragment-4 tr").stream().skip(1).toList();
            if (rankingRows.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No FITeT ranking found");
            }
            Elements td = rankingRows.get(0).select("td");                                     // data | posizione | punti | categoria
            Elements prev = rankingRows.size() > 1 ? rankingRows.get(1).select("td") : null;   // null = nessuna precedente

            FitetRanking ranking = fitetRankingRepository.findByAthleteId(athleteId)
                    .orElse(new FitetRanking());                                               // aggiorna o crea

            ranking.setAthleteId(athleteId);
            ranking.setRankingDate(LocalDate.parse(td.get(0).text(), FITET_DATE)); // "29/11/2026" → LocalDate
            ranking.setPosition(toInt(td.get(1).text()));                          // può essere vuota → null
            ranking.setPoints(toInt(td.get(2).text()));
            ranking.setCategory(td.get(3).text());
            ranking.setPreviousRankingDate(prev != null ? LocalDate.parse(prev.get(0).text(), FITET_DATE) : null);
            ranking.setPreviousPosition(prev != null ? toInt(prev.get(1).text()) : null);
            ranking.setPreviousPoints(prev != null ? toInt(prev.get(2).text()) : null);
            ranking.setLastUpdate(LocalDateTime.now());                            // quando l'abbiamo letta NOI

            FitetRanking saved = fitetRankingRepository.save(ranking);

            // 6. Squadra attuale (#fragment-3, "Campionati a squadre"): 1ª riga dopo l'intestazione = stagione più recente
            //    nessuna riga = l'atleta non gioca campionati a squadre → niente da salvare
            Optional<Element> teamRow = detail.select("#fragment-3 tr").stream().skip(1).findFirst();
            if (teamRow.isPresent()) {
                FitetTeam team = saveTeam(athleteId, teamRow.get().select("td"));
                // 6b. Classifica del girone: 1 chiamata in più, solo se conosciamo i codici del girone
                if (team.getGroupCode() != null && team.getSeasonCode() != null) {
                    pause(2000); // pausa tra le chiamate, per non "martellare" la FITeT
                    saveStanding(team);
                }
            }

            // 7. Restituisce il DTO (classifica + squadra)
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

    // Salva (o aggiorna) la squadra attuale dalla riga di "Campionati a squadre"
    // celle: stagione | campionato (link col girone) | tipo | squadra | posiz. | ID | V | S | %
    private FitetTeam saveTeam(String athleteId, Elements td) {
        FitetTeam team = fitetTeamRepository.findByAthleteId(athleteId).orElse(new FitetTeam());

        // link del campionato, es. ...Campionati.asp?CAMP=2016&ANNATA=41 → codici del girone e della stagione
        String championshipHref = td.get(1).select("a").attr("href");

        team.setAthleteId(athleteId);
        team.setSeason(td.get(0).text());
        team.setChampionship(td.get(1).text());          // text() di Jsoup toglie già a capo e spazi doppi
        team.setGroupCode(urlParam(championshipHref, "CAMP"));
        team.setSeasonCode(urlParam(championshipHref, "ANNATA"));
        team.setTeamName(td.get(3).text());
        team.setPosition(toInt(td.get(4).text()));
        team.setPlayed(toInt(td.get(5).text()));
        team.setWon(toInt(td.get(6).text()));
        team.setLost(toInt(td.get(7).text()));
        team.setLastUpdate(LocalDateTime.now());

        return fitetTeamRepository.save(team);
    }

    // Classifica del girone (ClassificaSquadre.asp): cerca la riga della NOSTRA squadra e salva i suoi numeri.
    // Se la pagina non risponde o cambia formato, NON blocca il refresh: restano i dati della squadra già salvati.
    // colonne: Soc. | SQUADRA | Punti | ID | IV | IPa | IP | PaV | PaP | SV | SP | PV | PP | Pe
    private void saveStanding(FitetTeam team) {
        try {
            Document standing = fetch(Jsoup.connect(PORTAL_URL + "ClassificaSquadre.asp?ANNATA=" + team.getSeasonCode()
                    + "&CAMP=" + team.getGroupCode()).method(Connection.Method.GET));

            // solo le righe delle squadre: quelle con il link "Percentuali.asp?SQUADRA=..." (le intestazioni non ce l'hanno)
            List<Element> rows = standing.select("tr").stream()
                    .filter(tr -> tr.selectFirst("a[href*=Percentuali.asp]") != null)
                    .toList();

            for (int i = 0; i < rows.size(); i++) {
                Elements td = rows.get(i).select("td");
                // i nomi FITeT hanno spazi doppi o finali ("RIPOSTO  ORION"): text() li normalizza, poi confronto senza maiuscole
                if (!td.get(1).text().equalsIgnoreCase(team.getTeamName())) {
                    continue;
                }
                team.setTeamCode(urlParam(td.get(1).select("a").attr("href"), "SQUADRA"));
                team.setStandingPosition(i + 1);          // le righe sono già in ordine di classifica
                team.setStandingTeams(rows.size());
                team.setStandingPoints(toInt(td.get(2).text()));
                team.setTiesPlayed(toInt(td.get(3).text()));
                team.setTiesWon(toInt(td.get(4).text()));
                team.setTiesDrawn(toInt(td.get(5).text()));
                team.setTiesLost(toInt(td.get(6).text()));
                team.setTeamGamesWon(toInt(td.get(7).text()));
                team.setTeamGamesLost(toInt(td.get(8).text()));
                team.setTeamSetsWon(toInt(td.get(9).text()));
                team.setTeamSetsLost(toInt(td.get(10).text()));
                team.setStandingUpdate(LocalDateTime.now());
                fitetTeamRepository.save(team);
                return;
            }
            // squadra non trovata nella classifica: niente da salvare (restano i dati precedenti)
        } catch (IOException | RuntimeException e) {
            // classifica non raggiungibile o formato diverso: il resto del refresh è già salvato, si va avanti
        }
    }

    // numero di un parametro nell'URL, es. urlParam("...?CAMP=2016&ANNATA=41", "CAMP") → 2016 (null se manca)
    private Integer urlParam(String url, String key) {
        Matcher matcher = Pattern.compile(key + "=(\\d+)").matcher(url);
        return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
    }

    // Entity → DTO (l'id interno non viene esposto); la squadra si aggiunge se c'è
    private FitetRankingResponseDTO toDTO(FitetRanking ranking) {
        FitetTeamDTO team = fitetTeamRepository.findByAthleteId(ranking.getAthleteId())
                .map(t -> new FitetTeamDTO(t.getSeason(), t.getChampionship(), t.getTeamName(), t.getGroupCode(),
                        t.getSeasonCode(), t.getPosition(), t.getPlayed(), t.getWon(), t.getLost(),
                        t.getStandingPosition(), t.getStandingTeams(), t.getStandingPoints(),
                        t.getTiesPlayed(), t.getTiesWon(), t.getTiesDrawn(), t.getTiesLost(),
                        t.getTeamGamesWon(), t.getTeamGamesLost(), t.getTeamSetsWon(), t.getTeamSetsLost()))
                .orElse(null);

        return new FitetRankingResponseDTO(
                ranking.getAthleteId(),
                ranking.getPoints(),
                ranking.getPosition(),
                ranking.getCategory(),
                ranking.getLastUpdate(),
                ranking.getRankingDate(),
                ranking.getPreviousPoints(),
                ranking.getPreviousPosition(),
                ranking.getPreviousRankingDate(),
                team);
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