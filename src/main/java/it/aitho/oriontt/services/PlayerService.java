package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.MatchSummaryDTO;
import it.aitho.oriontt.dto.PlayerDTO;
import it.aitho.oriontt.dto.PlayerNameDTO;
import it.aitho.oriontt.dto.PlayerProfileDTO;
import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.Player;
import it.aitho.oriontt.repositories.MatchRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
// annotation: Spring crea questa class e la può passare al Controller (Dependency Injection)
public class PlayerService {

    // il Repository che legge la tabella players e matches
    private final PlayerRepository playerRepository;
    private final MatchRepository matchRepository;
    private final ClubAccessService clubAccessService;   // ogni club vede solo i propri dati

    // constructor: Spring passa qui i Repository e il ClubAccessService (constructor injection)
    public PlayerService(PlayerRepository playerRepository, MatchRepository matchRepository,
                         ClubAccessService clubAccessService) {
        this.playerRepository = playerRepository;   // campo ← parametro
        this.matchRepository = matchRepository;
        this.clubAccessService = clubAccessService;
    }

    // Cerca un player per id: se non esiste → 404.
    // public: lo usa anche MatchService (createMatch), così il messaggio d'errore è scritto in UN solo punto
    public Player getPlayerOrThrow(Long id) {
        return playerRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found"));
    }

    // NUOVO · dall'id dell'ACCOUNT (preso dal token JWT) al Player collegato
    // 403 se l'account non ha un player (es. un admin senza profilo giocatore)
    // public: lo usa MatchService (updateSet, e poi conferma/rifiuto) per sapere CHI sta facendo l'azione
    public Player getPlayerByAccountIdOrThrow(Long accountId) {
        // findByAccountId restituisce Optional<Player> (lo stesso metodo che usa AuthService al login)
        return playerRepository.findByAccountId(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No player linked to this account"));
    }

    // GET /api/players → i giocatori del mio club, solo id e nome (l'email non esce)
    public List<PlayerNameDTO> getAllPlayers() {
        List<Player> players = clubAccessService.visiblePlayers();
        List<PlayerNameDTO> result = new ArrayList<>();          // lista vuota da riempire

        // per ogni Player creo il suo PlayerNameDTO e lo aggiungo a result
        for (Player player : players) {
            result.add(new PlayerNameDTO(player.getId(), player.getAccount().getFirstName(), player.getAccount().getLastName()));
        }
        return result;
    }

    // PATCH /api/players/{id} → aggiorna l'email
    // 404 se il giocatore non esiste; email salvata in minuscolo
    public PlayerDTO updateEmailPlayer(Long id, String email) {
        Player player = getPlayerOrThrow(id);

        player.getAccount().setEmail(email.trim().toLowerCase());   // sanificazione: tutto minuscolo
        playerRepository.save(player);          // ha già un id → UPDATE
        return toDTO(player);
    }

    // Converte Entity → DTO in UN solo punto:
    // se domani aggiungi un campo al DTO, lo cambi solo qui
    private PlayerDTO toDTO(Player player) {
        return new PlayerDTO(player.getId(), player.getAccount().getFirstName(), player.getAccount().getLastName(), player.getAccount().getEmail());
    }

    // GET PlayerProfile api/players/{id}/profile
    public PlayerProfileDTO getPlayerProfile(Long id) {
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid player id");
        }
        //dichiarazione di variabile player locale con inizializzazione
        Player player = getPlayerOrThrow(id);
        clubAccessService.checkCanSeePlayer(player);   // 403 se è di un altro club
        return new PlayerProfileDTO(player.getId(), player.getAccount().getFirstName(), player.getAccount().getLastName(), player.getAccount().getFitetCardNumber(), buildMatchSummaries(id));
    }

    // GET /api/players/{id}/matches
    public List<MatchSummaryDTO> getPlayerMatches(Long id) {

        // 400: id 0 o negativo
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid player id");
        }

        // 404 se non esiste, 403 se è di un altro club
        clubAccessService.checkCanSeePlayer(getPlayerOrThrow(id));

        // controlli superati → costruisco la lista
        return buildMatchSummaries(id);
    }

    // costruisce la lista delle partite di un giocatore: i controlli sull'id li fa chi lo chiama
    private List<MatchSummaryDTO> buildMatchSummaries(Long id) {

        // cerco tutte le partite dove il giocatore (id) è player1 OPPURE player2
        // il mio profilo: tutte · quello di un compagno: solo le partite che posso vedere
        List<Match> matches = clubAccessService.onlyVisible(matchRepository.findByPlayer1IdOrPlayer2Id(id, id));

        // lista risultato: all'inizio vuota, la riempio nel ciclo
        List<MatchSummaryDTO> result = new ArrayList<>();

        // ciclo ESTERNO: per ogni partita del giocatore
        // per ogni match di tipo Match dentro la lista matches
        for (Match match : matches) {

            // io sono player1 in questa partita? → serve per l'avversario e per leggere i MIEI punti nei set
            boolean isPlayer1 = match.getPlayer1().getId().equals(id);

            // ? : → se isPlayer1 è true prende player2, altrimenti player1
            Player opponent = isPlayer1 ? match.getPlayer2() : match.getPlayer1();

            // vinta / persa / null
            Boolean won;
            if (match.getWinner() == null) {
                won = null;                                   // partita non ancora finita (o annullata)
            } else if (match.getWinner().getId().equals(id)) {
                won = true;                                   // ho vinto io
            } else {
                won = false;                                  // ha vinto l'avversario
            }

            // set vinti: se io sono player1 i miei sono quelli di player1, altrimenti quelli di player2
            int setsWon = isPlayer1 ? match.countSetsWonByPlayer1() : match.countSetsWonByPlayer2();
            int opponentSetsWon = isPlayer1 ? match.countSetsWonByPlayer2() : match.countSetsWonByPlayer1();

            // creo il DTO con i dati di questa partita
            MatchSummaryDTO dto = new MatchSummaryDTO(
                    match.getId(),                            // matchId
                    opponent.getAccount().getFirstName(),     // nome avversario
                    opponent.getAccount().getLastName(),      // cognome avversario
                    match.getStatus(),                        // status
                    won,                                      // won (calcolato sopra)
                    match.getPlannedDate(),                   // data prevista
                    match.getFinishedAt(),                    // data di fine (null se non finita)
                    setsWon,
                    opponentSetsWon
            );

            // lo aggiungo alla lista risultato
            result.add(dto);
        }

        // restituisco la lista dei DTO (vuota se il giocatore non ha partite)
        return result;
    }
}