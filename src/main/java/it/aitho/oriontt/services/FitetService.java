package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.fitet.FitetRankingResponseDTO;
import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@Service
public class FitetService {

    private static final String BASE_URL = "http://archivio.fitet.org/"; // solo HTTP, l'HTTPS non funziona

    // ===== record = classi "contenitore" per il JSON di risposta =====
    public record TeamSeason(String season, String championship, Integer groupCode, Integer seasonCode,
                             String team, Integer position, int played, int won, int lost, int winPercent) {}
    public record RankingEntry(String date, Integer position, int points, String category) {}
    public record Tournament(String season, String date, String region, String name, String event, String round) {}
    public record FitetRanking(String cardNumber, String athleteId, String fullName,
                               TeamSeason currentTeam, RankingEntry currentRanking,
                               List<TeamSeason> teams, List<RankingEntry> rankingHistory,
                               List<Tournament> regionalTournaments) {}

    public FitetRankingResponseDTO getFitetRanking(String cardNumber) {
        try {
            // ===== CHIAMATA 1: ricerca per tessera (POST con form) =====
            Document search = fetch(Jsoup.connect(BASE_URL + "corpo.php")
                    .data("group1", "two")        // "two" = cerca per numero tessera
                    .data("tess", cardNumber)
                    .data("Submit1", "cerca")
                    .method(Connection.Method.POST));

            pause(2000); // PAUSA DI 2 SECONDI PRIMA DELLA SECONDA CHIAMATA

            // cerca il primo link che contiene "ATLETA=" → es. scheda.php?ATLETA=833999
            Element link = search.selectFirst("a[href*=ATLETA=]");
            if (link == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tessera non trovata: " + cardNumber);
            }
            String href = link.attr("href");
            String athleteId = href.substring(href.indexOf("ATLETA=") + 7);

            // testo del link: "1027354 - ROSANO NUNZIO LUCA (...)" → prende solo il nome
            String fullName = link.text().replaceFirst("^\\d+\\s*-\\s*", "").replaceFirst("\\s*\\(.*$", "");

            // ===== CHIAMATA 2: dettaglio atleta (GET) =====
            Document detail = fetch(Jsoup.connect(BASE_URL + "scheda_dettaglio_atleta.php?ATLETA=" + athleteId)
                    .method(Connection.Method.GET));

            List<TeamSeason> teams = parseTeams(detail);
            List<RankingEntry> ranking = parseRanking(detail);
            List<Tournament> tournaments = parseTournaments(detail);

            // REPOSITORY FITET_RANKING.SAVE(athlete_id, points, position, category, last_update)

            return new FitetRankingResponseDTO(cardNumber, athleteId, fullName,
                    teams.isEmpty() ? null : teams.get(0),       // prima riga = stagione più recente
                    ranking.isEmpty() ? null : ranking.get(0),   // prima riga = rilevazione più recente
                    teams, ranking, tournaments);

        } catch (IOException e) {
            // il sito FITeT non risponde o va in errore
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Errore nel contattare FITeT", e);
        }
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

    // ===== Campionati a squadre (#fragment-3), 1 riga di intestazione =====
    private List<TeamSeason> parseTeams(Document doc) {
        return doc.select("#fragment-3 tr").stream().skip(1).map(tr -> {
            var td = tr.select("td");
            String champHref = td.get(1).select("a").attr("href"); // ...Campionati.asp?CAMP=2016&ANNATA=41
            return new TeamSeason(
                    td.get(0).text(),
                    td.get(1).text(),
                    toInt(extract(champHref, "CAMP=")),
                    toInt(extract(champHref, "ANNATA=")),
                    td.get(3).text(),
                    toInt(td.get(4).text()),
                    toInt(td.get(5).text()),
                    toInt(td.get(6).text()),
                    toInt(td.get(7).text()),
                    (int) Math.round(Double.parseDouble(td.get(8).text()))); // 14.2857 → 14
        }).toList();
    }

    // ===== Storico classifica (#fragment-4), 1 riga di intestazione =====
    private List<RankingEntry> parseRanking(Document doc) {
        return doc.select("#fragment-4 tr").stream().skip(1).map(tr -> {
            var td = tr.select("td");
            return new RankingEntry(
                    td.get(0).text(),
                    toInt(td.get(1).text()),   // vuota prima del 30/06/2026 → null (non 0)
                    toInt(td.get(2).text()),
                    td.get(3).text());
        }).toList();
    }

    // ===== Tornei regionali (#fragment-2), 2 righe di intestazione =====
    private List<Tournament> parseTournaments(Document doc) {
        return doc.select("#fragment-2 tr").stream().skip(2).map(tr -> {
            var td = tr.select("td");
            return new Tournament(td.get(0).text(), td.get(1).text(), td.get(2).text(),
                    td.get(3).text(), td.get(4).text(), td.get(5).text());
        }).toList();
    }

    // testo → Integer; se vuoto restituisce null
    private Integer toInt(String value) {
        return (value == null || value.isBlank()) ? null : Integer.valueOf(value.trim());
    }

    // prende il numero dopo una chiave nell'URL, es. extract("...CAMP=2016&...", "CAMP=") → "2016"
    private String extract(String url, String key) {
        int i = url.indexOf(key);
        if (i < 0) return null;
        String rest = url.substring(i + key.length());
        int end = rest.indexOf('&');
        return end < 0 ? rest : rest.substring(0, end);
    }

    // ferma il thread per i millisecondi indicati
    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            // se qualcuno interrompe la pausa, ripristina il flag di interruzione e prosegue
            Thread.currentThread().interrupt();
        }
    }
}
