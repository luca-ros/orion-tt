package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import it.aitho.oriontt.dto.fitet.FitetTeamDTO;
import it.aitho.oriontt.dto.fitet.FitetTieDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.FitetRanking;
import it.aitho.oriontt.entities.FitetGroupRound;
import it.aitho.oriontt.entities.FitetTeam;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.FitetRankingRepository;
import it.aitho.oriontt.repositories.FitetGroupRoundRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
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
    private static final int REFRESH_COOLDOWN_DAYS = 9; // un aggiornamento FITeT ogni 9 giorni per account

    private final AccountRepository accountRepository;
    private final FitetRankingRepository fitetRankingRepository;
    private final FitetTeamRepository fitetTeamRepository;
    private final FitetGroupRoundRepository fitetGroupRoundRepository;

    // ===== COSTRUTTORE: Spring inietta i Repository =====
    public FitetService(AccountRepository accountRepository, FitetRankingRepository fitetRankingRepository,
                        FitetTeamRepository fitetTeamRepository, FitetGroupRoundRepository fitetGroupRoundRepository) {
        this.accountRepository = accountRepository;
        this.fitetRankingRepository = fitetRankingRepository;
        this.fitetTeamRepository = fitetTeamRepository;
        this.fitetGroupRoundRepository = fitetGroupRoundRepository;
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

        // 2b. 429 se questo ACCOUNT ha aggiornato meno di 9 giorni fa E ha già i dati della tessera attuale.
        //     Senza dati (tessera appena inserita o cambiata) il primo aggiornamento è sempre permesso:
        //     a impedire gli abusi ci pensa il limite sul CAMBIO di tessera (AccountService.updateMyFitetCard).
        LocalDateTime previousRefresh = account.getFitetLastRefresh();
        if (previousRefresh != null && account.getFitetAthleteId() != null) {
            LocalDateTime nextRefresh = previousRefresh.plusDays(REFRESH_COOLDOWN_DAYS);
            if (LocalDateTime.now().isBefore(nextRefresh)) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Next FITeT refresh available on " + nextRefresh.toLocalDate());
            }
        }

        // 2c. "prenoto" il refresh SUBITO, prima delle chiamate: un doppio clic o due schede aperte
        //     trovano già la data nuova e ricevono 429 invece di partire in parallelo.
        //     Se poi qualcosa va storto (FITeT giù, tessera non trovata), la prenotazione viene annullata.
        account.setFitetLastRefresh(LocalDateTime.now());
        accountRepository.save(account);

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
                    // 6c. Calendario del girone: risultati di ogni incontro (1 chiamata in più)
                    pause(2000);
                    saveRounds(team);
                }
            }

            // 7. Restituisce il DTO (classifica + squadra)
            return toDTO(saved);

        } catch (IOException e) {
            // 502 se il sito FITeT non risponde o va in errore → il refresh non conta, si può riprovare
            cancelRefresh(account, previousRefresh);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Error contacting FITeT", e);

        } catch (RuntimeException e) {
            cancelRefresh(account, previousRefresh);   // anche un errore (es. tessera non trovata) non consuma il refresh
            // i nostri errori (400, 404) passano invariati
            if (e instanceof ResponseStatusException rse) throw rse;
            // tutto il resto (numero o data illeggibili, cella mancante...) = pagina FITeT diversa dal previsto → 502
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unexpected FITeT format", e);
        }
    }

    // Annulla la "prenotazione" del refresh (rimette la data di prima): usato quando il refresh fallisce
    private void cancelRefresh(Account account, LocalDateTime previousRefresh) {
        account.setFitetLastRefresh(previousRefresh);
        accountRepository.save(account);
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

    // Calendario del girone (Calendario.asp): una TABLE per giornata, intestazione "N^ Giornata",
    // poi una riga per incontro con 8 celle: data A | ora A | risultato A | casa | ospite | risultato R | ora R | data R
    // (A = andata, R = ritorno: al ritorno casa e ospite si scambiano). Partita non giocata = " - ".
    // Si salva tutto il girone: è uguale per tutti i giocatori della stessa squadra.
    // Come la classifica, se qualcosa va storto NON blocca il refresh.
    private void saveRounds(FitetTeam team) {
        try {
            Document calendar = fetch(Jsoup.connect(PORTAL_URL + "Calendario.asp?ANNO=" + team.getSeasonCode()
                    + "&CAM=" + team.getGroupCode()).method(Connection.Method.GET));

            List<FitetGroupRound> rounds = new ArrayList<>();
            for (Element table : calendar.select("table")) {
                // solo le tabelle "foglia": se una tabella ne contiene altre, le sue righe verrebbero contate due volte
                if (table.select("table").size() > 1) {
                    continue;
                }
                // numero della giornata dall'intestazione, es. "4^ Giornata" → 4 (tabelle senza intestazione: saltate)
                Matcher roundMatcher = Pattern.compile("(\\d+)\\s*\\^\\s*Giornata", Pattern.CASE_INSENSITIVE).matcher(table.text());
                if (!roundMatcher.find()) {
                    continue;
                }
                int roundNumber = Integer.parseInt(roundMatcher.group(1));

                for (Element tr : table.select("tr")) {
                    Elements td = tr.select("td");
                    if (td.size() != 8) {
                        continue; // intestazione o riga vuota
                    }
                    String home = td.get(3).text();   // text() normalizza gli spazi doppi o finali dei nomi
                    String away = td.get(4).text();
                    // andata: "casa" gioca in casa · ritorno: si scambiano
                    rounds.add(newRound(team, roundNumber, "ANDATA", td.get(0).text(), home, away, td.get(2).text()));
                    rounds.add(newRound(team, roundNumber, "RITORNO", td.get(7).text(), away, home, td.get(5).text()));
                }
            }
            if (rounds.isEmpty()) {
                return; // pagina diversa dal previsto: teniamo il calendario già salvato
            }

            // sostituisce il calendario salvato del girone con quello appena letto
            fitetGroupRoundRepository.deleteAll(
                    fitetGroupRoundRepository.findBySeasonCodeAndGroupCode(team.getSeasonCode(), team.getGroupCode()));
            fitetGroupRoundRepository.saveAll(rounds);
        } catch (IOException | RuntimeException e) {
            // calendario non raggiungibile o formato diverso: il resto del refresh è già salvato
        }
    }

    // ⚠️ DA VERIFICARE sul ritorno: diamo per scontato che il risultato sia scritto come "squadra di casa - ospite"
    // di QUEL incontro. Oggi si gioca l'andata, quindi lo vedremo quando ci saranno i primi ritorni.
    private FitetGroupRound newRound(FitetTeam team, int roundNumber, String leg, String date,
                                     String home, String away, String result) {
        FitetGroupRound round = new FitetGroupRound();
        round.setSeasonCode(team.getSeasonCode());
        round.setGroupCode(team.getGroupCode());
        round.setRoundNumber(roundNumber);
        round.setLeg(leg);
        round.setMatchDate(parseDate(date));
        round.setHomeTeam(home);
        round.setAwayTeam(away);
        // risultato "4 - 3" → 4 e 3; " - " (non giocata) → null
        Matcher score = Pattern.compile("(\\d+)\\s*-\\s*(\\d+)").matcher(result);
        if (score.find()) {
            round.setHomeGames(Integer.valueOf(score.group(1)));
            round.setAwayGames(Integer.valueOf(score.group(2)));
        }
        round.setLastUpdate(LocalDateTime.now());
        return round;
    }

    // "21/11/2026" → LocalDate; formato diverso o vuoto → null (la data non è indispensabile)
    private LocalDate parseDate(String text) {
        Matcher m = Pattern.compile("\\d{2}/\\d{2}/\\d{4}").matcher(text);
        return m.find() ? LocalDate.parse(m.group(), FITET_DATE) : null;
    }

    // Punti in classifica di un incontro, dalle partite vinte (un incontro = 7 partite):
    // 5-2, 6-1, 7-0 → 3 a chi vince, 0 a chi perde · 4-3 → 2 a chi vince, 1 a chi perde
    private int tiePoints(int ourGames, int theirGames) {
        if (ourGames > theirGames) {
            return ourGames - theirGames >= 3 ? 3 : 2;   // vittoria netta o di misura
        }
        if (ourGames < theirGames) {
            return theirGames - ourGames >= 3 ? 0 : 1;   // sconfitta netta o di misura
        }
        return 1;                                        // pareggio (non previsto con 7 partite): 1 punto
    }

    // Ultimi 5 incontri GIOCATI della squadra, dal più vecchio al più recente, visti dalla nostra parte
    private List<FitetTieDTO> lastTies(FitetTeam team) {
        if (team.getSeasonCode() == null || team.getGroupCode() == null) {
            return List.of();
        }
        String us = team.getTeamName();
        List<FitetTieDTO> ties = fitetGroupRoundRepository
                .findBySeasonCodeAndGroupCode(team.getSeasonCode(), team.getGroupCode()).stream()
                .filter(r -> r.getHomeGames() != null && r.getAwayGames() != null)               // solo giocati
                .filter(r -> r.getHomeTeam().equalsIgnoreCase(us) || r.getAwayTeam().equalsIgnoreCase(us))
                // ordine: data (se c'è), poi andata prima del ritorno, poi giornata
                .sorted(Comparator.comparing(FitetGroupRound::getMatchDate, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(FitetGroupRound::getLeg)
                        .thenComparing(FitetGroupRound::getRoundNumber))
                .map(r -> {
                    boolean home = r.getHomeTeam().equalsIgnoreCase(us);
                    int our = home ? r.getHomeGames() : r.getAwayGames();
                    int their = home ? r.getAwayGames() : r.getHomeGames();
                    return new FitetTieDTO(r.getRoundNumber(), r.getLeg(), r.getMatchDate(),
                            home ? r.getAwayTeam() : r.getHomeTeam(), home, our, their, tiePoints(our, their));
                })
                .toList();
        return ties.size() > 5 ? ties.subList(ties.size() - 5, ties.size()) : ties;
    }

    // Entity → DTO (l'id interno non viene esposto); la squadra si aggiunge se c'è
    private FitetRankingResponseDTO toDTO(FitetRanking ranking) {
        FitetTeamDTO team = fitetTeamRepository.findByAthleteId(ranking.getAthleteId())
                .map(t -> new FitetTeamDTO(t.getSeason(), t.getChampionship(), t.getTeamName(), t.getGroupCode(),
                        t.getSeasonCode(), t.getPosition(), t.getPlayed(), t.getWon(), t.getLost(),
                        t.getStandingPosition(), t.getStandingTeams(), t.getStandingPoints(),
                        t.getTiesPlayed(), t.getTiesWon(), t.getTiesDrawn(), t.getTiesLost(),
                        t.getTeamGamesWon(), t.getTeamGamesLost(), t.getTeamSetsWon(), t.getTeamSetsLost(),
                        lastTies(t)))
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