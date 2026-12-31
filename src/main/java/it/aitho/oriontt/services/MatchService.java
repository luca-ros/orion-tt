package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.CorrectionRequestDTO;
import it.aitho.oriontt.dto.CreateMatchRequestDTO;
import it.aitho.oriontt.dto.ResolveMatchRequestDTO;
import it.aitho.oriontt.dto.UpdateSetRequestDTO;
import it.aitho.oriontt.entities.*;
import it.aitho.oriontt.repositories.MatchCorrectionRepository;
import it.aitho.oriontt.repositories.MatchRepository;
import it.aitho.oriontt.repositories.MatchSetRepository;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class MatchService {

    private static final int REMINDER_HOURS = 20;         // promemoria: 4 ore prima della conferma automatica
    private static final int AUTO_CONFIRM_HOURS = 24;     // conferme: dopo 24h → FINISHED
    private static final int REFEREE_HOURS = 12;          // arbitro: dopo 12h → decide l'admin
    private final MatchRepository matchRepository;
    private final MatchSetRepository matchSetRepository;
    private final PlayerService playerService;
    private final MatchCorrectionRepository matchCorrectionRepository;
    private final NotificationService notificationService;
    private final ClubAccessService clubAccessService;   // ogni club vede solo i propri dati

    // Costruttore: Spring passa qui i Repository e il PlayerService (constructor injection)
    public MatchService(MatchRepository matchRepository, MatchSetRepository matchSetRepository, PlayerService playerService, MatchCorrectionRepository matchCorrectionRepository, NotificationService notificationService, ClubAccessService clubAccessService) {
        this.matchRepository = matchRepository;
        this.matchSetRepository = matchSetRepository;
        this.playerService = playerService;
        this.matchCorrectionRepository = matchCorrectionRepository;
        this.notificationService = notificationService;
        this.clubAccessService = clubAccessService;
    }

    // Le partite del mio club, più le mie giocate altrove (senza club: solo le mie)
    public List<Match> getAllMatches() {
        return clubAccessService.visibleMatches();
    }

    // Tutte le contestate, di ogni club: solo per l'admin dell'app (vedi SecurityConfig)
    public List<Match> getDisputedMatches() {
        return matchRepository.findByStatus(MatchStatus.DISPUTED);
    }

    public Match getMatchById(Long id) {

        // id 0 o negativo: input sbagliato a priori → 400 Bad Request
        if (id <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid match id");
        }

        // orElseThrow: se l'Optional è vuoto, lancia il 404
        Match match = matchRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found"));
        clubAccessService.checkCanSeeMatch(match);   // 403 se è di un altro club
        return match;
    }

    public Long createMatch(CreateMatchRequestDTO request, Long accountId) {
        if (request.getPlayer1Id().equals(request.getPlayer2Id())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Players must be different");

        }

        // Fuso orario italiano: il server potrebbe usarne un altro
        ZoneId rome = ZoneId.of("Europe/Rome");   // import java.time.ZoneId

        // oggi, solo il giorno (senza ora)          import java.time.LocalDate
        LocalDate today = LocalDate.now(rome);

        // la data arrivata dal Body, convertita da Date a LocalDate
        LocalDate matchDay = request.getPlannedDate().toInstant().atZone(rome).toLocalDate();

        // || = basta UNA delle due condizioni vera per bloccare la partita
        // isAfter(today)                → data dopo oggi
        // isBefore(today.minusDays(7))  → data più vecchia di 7 giorni

        if (matchDay.isAfter(today) || matchDay.isBefore(today.minusDays(7))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Match date not allowed");
        }

        // 404 se uno dei due player non esiste (controllo dentro PlayerService)
        Player player1 = playerService.getPlayerOrThrow(request.getPlayer1Id());
        Player player2 = playerService.getPlayerOrThrow(request.getPlayer2Id());

        // 403 se uno dei due non è del mio club (gli ospiti si aggiungeranno più avanti)
        clubAccessService.checkCanSeePlayer(player1);
        clubAccessService.checkCanSeePlayer(player2);

        // deve creare un match nel database
        Match match = new Match();
        match.setPlayer1(player1);
        match.setPlayer2(player2);
        match.setPlannedDate(request.getPlannedDate());
        match.setStatus(MatchStatus.SCHEDULED);
        match.setCreatedBy(playerService.getPlayerByAccountIdOrThrow(accountId));
        match.setClub(clubAccessService.clubOf(accountId));   // il club di oggi: resta questo per sempre

        return matchRepository.save(match).getId();
    }


    // AVVIO PARTITA: crea il primo set vuoto e mette la partita IN_PROGRESS
    // @Transactional: INSERT del set + UPDATE del match valgono come un'unica operazione
    // (se una fallisce, il database torna com'era)
    @Transactional
    public Match startMatch(Long id) {

        // blocco 1: 400 se id <= 0, 404 se non esiste → lo fa già getMatchById
        Match match = getMatchById(id);

        // blocco 2: 409 se la partita non è SCHEDULED (già iniziata, finita o annullata)
        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match already started or finished");
        }

        // blocco 3: INSERT del primo set vuoto (0-0) collegato a questa partita
        MatchSet firstSet = new MatchSet();
        firstSet.setMatch(match);
        firstSet.setSetNumber(1);
        firstSet.setPlayer1Points(0);
        firstSet.setPlayer2Points(0);
        matchSetRepository.save(firstSet);

        // blocco 4: UPDATE dello status → IN_PROGRESS
        match.setStatus(MatchStatus.IN_PROGRESS);
        // save con l'id già presente = UPDATE (non crea una nuova riga)
        return matchRepository.save(match);
    }

    // ANNULLA PARTITA: PATCH /api/matches/{id}/cancel
// solo se da iniziare o in corso → CANCELLED, senza vincitore (resta nel DB)
    @Transactional
    public Match cancelMatch(Long id, Long accountId) {

        // blocco 1: 400 / 404 sulla partita
        Match match = getMatchById(id);

        // blocco 2: chi sta annullando? 403 se l'account non ha un player
        Player player = playerService.getPlayerByAccountIdOrThrow(accountId);

        // blocco 3: 409 se non è né da iniziare né in corso
        // && = blocco solo se sono vere TUTTE E DUE (non è l'una E non è l'altra)
        if (match.getStatus() != MatchStatus.SCHEDULED && match.getStatus() != MatchStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match cannot be cancelled");
        }

        // blocco 4: 403 se non è player1, né player2, né chi l'ha creata
        boolean isPlayer1 = player.getId().equals(match.getPlayer1().getId());
        boolean isPlayer2 = player.getId().equals(match.getPlayer2().getId());
        // createdBy è null nelle partite vecchie: senza il primo controllo → NullPointerException
        boolean isCreator = match.getCreatedBy() != null
                && player.getId().equals(match.getCreatedBy().getId());
        if (!isPlayer1 && !isPlayer2 && !isCreator) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the players or the creator can cancel");
        }

        // blocco 5: UPDATE dello status
        match.setStatus(MatchStatus.CANCELLED);
        return matchRepository.save(match);
    }

    // SALVA SET: aggiorna il punteggio del set aperto (solo se la partita è IN_PROGRESS)
    // accountId = id dell'account loggato, letto dal token nel Controller (chi sta segnando i punti)
    @Transactional
    public Match updateSet(Long id, Integer setNumber, UpdateSetRequestDTO request, Long accountId) {

        // blocco 1: 400 se id <= 0, 404 se non esiste → lo fa già getMatchById
        Match match = getMatchById(id);

        // blocco 1b: chi sta segnando i punti? 403 se l'account non ha un player
        // può essere uno dei due giocatori OPPURE un esterno (arbitro): qualsiasi player va bene
        Player scorer = playerService.getPlayerByAccountIdOrThrow(accountId);

        // blocco 2: 409 se la partita non è IN_PROGRESS (SCHEDULED, PENDING_CONFIRMATION, FINISHED o CANCELLED)
        if (match.getStatus() != MatchStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match not in progress");
        }

        // Leggo i punti dal Body: request è il DTO, i getter leggono i suoi campi
        Integer p1 = request.getPlayer1Points();
        Integer p2 = request.getPlayer2Points();

        // blocco 3: 400 se il punteggio non è valido
        // campi mancanti nel JSON o punti negativi
        if (p1 == null || p2 == null || p1 < 0 || p2 < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid score");
        }

        int max = Math.max(p1, p2);        // punti di chi ha vinto il set
        int diff = Math.abs(p1 - p2);      // differenza, sempre positiva

        // regola del set:
        // max = 11 → differenza ≥ 2   (es. 11-9 ok, 11-10 no)
        // max > 11 → differenza = 2   (es. 12-10 ok, 13-10 no)
        boolean valid = (max == 11 && diff >= 2) || (max > 11 && diff == 2);

        if (!valid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid score");
        }

        // blocco 4: recupero il set aperto (set_number più alto della partita)
        MatchSet openSet = matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Open set not found"));

        // 409 se il setNumber dell'URL NON è uguale a quello del set aperto
        if (!setNumber.equals(openSet.getSetNumber())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Set already saved or not current");
        }

        // blocco 5: UPDATE del set aperto con i punti arrivati dal Body
        openSet.setPlayer1Points(p1);
        openSet.setPlayer2Points(p2);
        matchSetRepository.save(openSet);   // ha già un id → UPDATE

        // blocco 6: conto i set vinti da ciascun giocatore (il calcolo lo fa la partita stessa)
        int setsWonP1 = match.countSetsWonByPlayer1();
        int setsWonP2 = match.countSetsWonByPlayer2();

        // blocco 7: partita finita o set successivo?
        if (setsWonP1 == 3 || setsWonP2 == 3) {
            // qualcuno ha vinto 3 set → la partita NON è ancora FINISHED:
            // va in PENDING_CONFIRMATION e aspetta la conferma dei due giocatori
            match.setStatus(MatchStatus.PENDING_CONFIRMATION);
            // il vincitore si salva subito (si sa già chi ha vinto 3 set)
            // ? : = "se vero prendi il primo, altrimenti il secondo"
            match.setWinner(setsWonP1 == 3 ? match.getPlayer1() : match.getPlayer2());
            // finishedAt = quando la partita è finita sul tavolo, non quando arriva la conferma
            match.setFinishedAt(LocalDateTime.now());

            // chi ha chiuso la partita (uno dei due giocatori oppure un arbitro esterno)
            match.setClosedBy(scorer);

            // se a chiudere è uno dei due giocatori, la SUA conferma è già fatta
            // se è un esterno, restano false tutte e due → devono confermare entrambi
            // equals sugli id: confronto i numeri, non gli oggetti
            if (scorer.getId().equals(match.getPlayer1().getId())) {
                match.setPlayer1Confirmed(true);
            } else if (scorer.getId().equals(match.getPlayer2().getId())) {
                match.setPlayer2Confirmed(true);
            }
            // avviso solo chi deve ancora confermare:
            // ha chiuso un giocatore → 1 notifica, ha chiuso un arbitro → 2
            if (!match.isPlayer1Confirmed()) {
                notificationService.notifyMatchToConfirm(match.getPlayer1(), match);
            }
            if (!match.isPlayer2Confirmed()) {
                notificationService.notifyMatchToConfirm(match.getPlayer2(), match);
            }
        } else {
            // nessuno a 3 → INSERT del set successivo vuoto (es. dopo il set 2 crea il set 3, 0-0)
            MatchSet nextSet = new MatchSet();
            nextSet.setMatch(match);
            nextSet.setSetNumber(setNumber + 1);
            nextSet.setPlayer1Points(0);
            nextSet.setPlayer2Points(0);
            matchSetRepository.save(nextSet);  // INSERT nel DB
            match.getMatchSets().add(nextSet); // ← aggiunge il set anche alla lista in memoria → compare nel JSON
        }

        // salvo il match e lo restituisco al Controller
        return matchRepository.save(match);
    }

    // CONFERMA RISULTATO: PATCH /api/matches/{id}/confirm
    // il giocatore loggato conferma il risultato; quando hanno confermato tutti e due → FINISHED
    @Transactional
    public Match confirmMatch(Long id, Long accountId) {

        // blocco 1: 400 / 404 sulla partita → getMatchById
        Match match = getMatchById(id);

        // blocco 2: chi sta confermando? 403 se l'account non ha un player
        Player player = playerService.getPlayerByAccountIdOrThrow(accountId);

        // blocco 3: 409 se la partita non aspetta conferme
        if (match.getStatus() != MatchStatus.PENDING_CONFIRMATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match not waiting for confirmation");
        }

        // blocco 4: è uno dei due giocatori? (un arbitro esterno NON può confermare)
        boolean isPlayer1 = player.getId().equals(match.getPlayer1().getId());
        boolean isPlayer2 = player.getId().equals(match.getPlayer2().getId());
        if (!isPlayer1 && !isPlayer2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the players of this match can confirm");
        }

        // blocco 5: segno la SUA conferma · 409 se aveva già confermato
        if (isPlayer1) {
            if (match.isPlayer1Confirmed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Already confirmed");
            }
            match.setPlayer1Confirmed(true);
        } else {
            if (match.isPlayer2Confirmed()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Already confirmed");
            }
            match.setPlayer2Confirmed(true);
        }

        // blocco 6: confermato da tutti e due → risultato ufficiale
        if (match.isPlayer1Confirmed() && match.isPlayer2Confirmed()) {
            match.setStatus(MatchStatus.FINISHED);
        }

        // notifiche: si spegne solo la SUA, l'altro giocatore potrebbe dover ancora confermare
        notificationService.completeForAccount(accountId, NotificationType.MATCH_TO_CONFIRM, id);


        return matchRepository.save(match);   // ha già un id → UPDATE
    }

    // RIFIUTO RISULTATO: PATCH /api/matches/{id}/reject
    // basta che UNO dei due giocatori rifiuti → DISPUTED: decide l'arbitro terzo o l'admin (resolveMatch)
    // il vincitore calcolato dai set resta salvato fino alla decisione
    @Transactional
    public Match rejectMatch(Long id, Long accountId) {

        // blocco 1: 400 / 404 sulla partita
        Match match = getMatchById(id);

        // blocco 2: chi sta rifiutando? 403 se l'account non ha un player
        Player player = playerService.getPlayerByAccountIdOrThrow(accountId);

        // blocco 3: 409 se la partita non aspetta conferme
        if (match.getStatus() != MatchStatus.PENDING_CONFIRMATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match not waiting for confirmation");
        }

        // blocco 4: 403 se non è uno dei due giocatori
        boolean isPlayer1 = player.getId().equals(match.getPlayer1().getId());
        boolean isPlayer2 = player.getId().equals(match.getPlayer2().getId());
        if (!isPlayer1 && !isPlayer2) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the players of this match can reject");
        }

        // blocco 4b: 409 se ha già confermato, non può più contestare
        // chi chiude la partita ha già confermato in automatico
        boolean alreadyConfirmed = isPlayer1 ? match.isPlayer1Confirmed() : match.isPlayer2Confirmed();
        if (alreadyConfirmed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Already confirmed");
        }

        // blocco 5: contestata → decide un terzo (il winner calcolato dai set RESTA)
        match.setStatus(MatchStatus.DISPUTED);
        match.setDisputedAt(LocalDateTime.now());   // parte il timer di 12h
        match.setDisputedBy(player);                // chi ha rifiutato

        // chi decide? l'admin se non c'è un arbitro terzo
        Player closedBy = match.getClosedBy();
        boolean refereeIsPlayer = closedBy == null
                || closedBy.getId().equals(match.getPlayer1().getId())
                || closedBy.getId().equals(match.getPlayer2().getId());

        match.setEscalatedToAdmin(refereeIsPlayer);

        // notifiche: nessuno deve più confermare, ora qualcuno deve decidere
        notificationService.completeForAll(NotificationType.MATCH_TO_CONFIRM, id);
        notificationService.notifyMatchDisputed(match);   // avvisa l'arbitro o gli admin

        return matchRepository.save(match);
    }

    // DECISIONE SU PARTITA CONTESTATA: PATCH /api/matches/{id}/resolve
    // decide l'arbitro terzo (escalatedToAdmin = false) oppure l'admin (escalatedToAdmin = true)
    @Transactional
    public Match resolveMatch(Long id, Long accountId, ResolveMatchRequestDTO request, boolean isAdmin) {

        // blocco 4: 400 / 404 sulla partita → getMatchById
        Match match = getMatchById(id);

        // blocco 4: 409 se la partita non è contestata (problema di STATO)
        if (match.getStatus() != MatchStatus.DISPUTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match is not disputed");
        }

        // blocco 5: chi può decidere? (problema di PERSONA → 403)
        if (!match.isEscalatedToAdmin()) {
            // tocca all'ARBITRO TERZO: il giocatore loggato deve essere chi ha chiuso la partita
            Player player = playerService.getPlayerByAccountIdOrThrow(accountId);   // token → account → player
            if (!player.getId().equals(match.getClosedBy().getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the referee can decide this match");
            }
        } else if (!isAdmin) {
            // tocca all'ADMIN, ma chi chiama non lo è
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the admin can decide this match");
        }

        // blocco 6: l'azione scelta → nuovo stato della partita
        switch (request.getAction()) {
            case CONFIRM -> {
                // il risultato era giusto: il winner calcolato dai set RESTA
                match.setStatus(MatchStatus.FINISHED);
                match.setCloseReason(CloseReason.NORMAL);
            }
            case CANCEL -> {
                // partita annullata: nessun vincitore (i set restano nel DB)
                match.setStatus(MatchStatus.CANCELLED);
                match.setWinner(null);
            }
            case RETIRED, WALKOVER -> {
                // ritiro o tavolino: il vincitore lo sceglie chi decide (deve essere uno dei 2 giocatori)
                match.setWinner(getWinnerFromRequest(match, request.getWinnerId()));   // 400 se non valido
                match.setStatus(MatchStatus.FINISHED);
                match.setCloseReason(request.getAction() == ResolveAction.RETIRED
                        ? CloseReason.RETIRED : CloseReason.WALKOVER);
            }
            case ESCALATE -> {
                // l'arbitro passa la decisione all'admin: la partita RESTA DISPUTED
                if (isAdmin && match.isEscalatedToAdmin()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Admin cannot escalate");
                }
                match.setEscalatedToAdmin(true);

                // notifiche: PRIMA spengo quella dell'arbitro, POI avviso gli admin
                // al contrario spegnerei anche quelle nuove
                notificationService.completeForAll(NotificationType.MATCH_DISPUTED, id);
                notificationService.notifyMatchDisputed(match);
                return matchRepository.save(match);
            }
            case null -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action is required");
        }

        // tracciabilità: chi ha deciso e quando
        match.setResolvedByAccountId(accountId);
        match.setResolvedAt(LocalDateTime.now());

        // notifiche: decisione presa, si spegne per tutti
        notificationService.completeForAll(NotificationType.MATCH_DISPUTED, id);

        return matchRepository.save(match);   // blocco 7: UPDATE matches
    }

    // CORREZIONE ADMIN: PATCH /api/matches/{id}/correction
    // la partita NON torna mai indietro di stato: resta FINISHED (o va in CANCELLED) e la modifica va nello storico
    @Transactional
    public Match correctMatch(Long id, Long accountId, CorrectionRequestDTO request, boolean isAdmin) {

        // 403: solo l'admin può correggere (problema di PERSONA)
        if (!isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the admin can correct a match");
        }

        // 400 / 404 sulla partita
        Match match = getMatchById(id);

        // 409: si corregge solo una FINISHED o una DISPUTED già passata all'admin (problema di STATO)
        boolean correctable = match.getStatus() == MatchStatus.FINISHED
                || (match.getStatus() == MatchStatus.DISPUTED && match.isEscalatedToAdmin());
        if (!correctable) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Match cannot be corrected");
        }

        // 400: tipo e motivo obbligatori
        if (request.getType() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Correction type is required");
        }
        if (request.getReason() == null || request.getReason().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reason is required");
        }

        // foto "PRIMA" della modifica, per lo storico
        String oldValue = describe(match);

        switch (request.getType()) {
            case SETS -> {
                replaceSets(match, request.getSets());           // valida + aggiorna i set (400 se non validi)
                // fonte unica di verità: il vincitore si RICALCOLA dai set, non si sceglie
                match.setWinner(match.countSetsWonByPlayer1() == 3 ? match.getPlayer1() : match.getPlayer2());
                match.setStatus(MatchStatus.FINISHED);
                match.setCloseReason(CloseReason.NORMAL);
            }
            case WINNER -> {
                if (request.getCloseReason() != CloseReason.RETIRED && request.getCloseReason() != CloseReason.WALKOVER) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "closeReason must be RETIRED or WALKOVER");
                }
                match.setWinner(getWinnerFromRequest(match, request.getWinnerId()));   // riuso dalla Fase 2
                match.setStatus(MatchStatus.FINISHED);
                match.setCloseReason(request.getCloseReason());
            }
            case CANCEL -> {
                match.setStatus(MatchStatus.CANCELLED);
                match.setWinner(null);
            }
        }

        // tracciabilità sulla partita (utile se era DISPUTED: ora è decisa)
        match.setResolvedByAccountId(accountId);
        match.setResolvedAt(LocalDateTime.now());

        // storico: una riga con prima e dopo
        matchCorrectionRepository.save(new MatchCorrection(
                match, accountId, request.getType(), request.getReason(), oldValue, describe(match)));

        // notifiche: corretta = decisa, si spegne per tutti gli admin
        notificationService.completeForAll(NotificationType.MATCH_DISPUTED, id);

        return matchRepository.save(match);
    }

    // private: sostituisce i punteggi dei set con quelli corretti (la posizione nella lista = numero del set)
    // regole: ogni set valido, alla fine UNO solo arriva a 3, e nessun set dopo che la partita è decisa
    private void replaceSets(Match match, List<UpdateSetRequestDTO> newSets) {
        if (newSets == null || newSets.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sets are required");
        }

        int won1 = 0, won2 = 0;
        for (int i = 0; i < newSets.size(); i++) {
            if (won1 == 3 || won2 == 3) {      // c'è un set DOPO che qualcuno aveva già vinto
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many sets");
            }
            UpdateSetRequestDTO s = newSets.get(i);
            if (s == null) {                   // es. "sets": [null]
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid score");
            }
            validateSetScore(s.getPlayer1Points(), s.getPlayer2Points());   // 400 se non valido
            if (s.getPlayer1Points() > s.getPlayer2Points()) won1++;
            else won2++;
        }
        if (won1 != 3 && won2 != 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nobody won 3 sets");
        }

        List<MatchSet> sets = match.getMatchSets();
        // aggiorno i set esistenti o ne creo di nuovi
        for (int i = 0; i < newSets.size(); i++) {
            MatchSet set;
            if (i < sets.size()) {
                set = sets.get(i);                    // esiste → UPDATE
            } else {
                set = new MatchSet();                 // non esiste → INSERT
                set.setMatch(match);
                set.setSetNumber(i + 1);
                sets.add(set);
            }
            set.setPlayer1Points(newSets.get(i).getPlayer1Points());
            set.setPlayer2Points(newSets.get(i).getPlayer2Points());
            matchSetRepository.save(set);
        }
        // set in più rispetto alla correzione (es. era 3-2, diventa 3-0) → DELETE
        while (sets.size() > newSets.size()) {
            MatchSet extra = sets.remove(sets.size() - 1);
            matchSetRepository.delete(extra);
        }
    }

    // private: regola del set (stessa di updateSet) → 400 se non valido
    private void validateSetScore(Integer p1, Integer p2) {
        if (p1 == null || p2 == null || p1 < 0 || p2 < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid score");
        }
        int max = Math.max(p1, p2);
        int diff = Math.abs(p1 - p2);
        boolean valid = (max == 11 && diff >= 2) || (max > 11 && diff == 2);
        if (!valid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid score");
        }
    }

    // private: la partita in una riga leggibile, per lo storico (es. "FINISHED · 11-7 9-11 11-5 11-8 · winner 1 · NORMAL")
    private String describe(Match match) {
        StringBuilder sb = new StringBuilder(match.getStatus().name()).append(" · ");
        for (MatchSet s : match.getMatchSets()) {
            sb.append(s.getPlayer1Points()).append("-").append(s.getPlayer2Points()).append(" ");
        }
        sb.append("· winner ").append(match.getWinner() == null ? "-" : match.getWinner().getId());
        sb.append(" · ").append(match.getCloseReason() == null ? "-" : match.getCloseReason());
        return sb.toString();
    }


    // private: il vincitore indicato nel Body deve essere player1 o player2 → altrimenti 400
    private Player getWinnerFromRequest(Match match, Long winnerId) {
        if (winnerId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "winnerId is required");
        }
        if (winnerId.equals(match.getPlayer1().getId())) return match.getPlayer1();
        if (winnerId.equals(match.getPlayer2().getId())) return match.getPlayer2();
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Winner must be one of the two players");
    }

    // TIMER: Spring lo chiama da solo ogni 10 minuti (600000 ms), senza nessuna richiesta HTTP
    @Scheduled(fixedDelay = 600000)
    @Transactional
    public void processExpiredMatches() {
        LocalDateTime now = LocalDateTime.now();

        // A · nessuno ha risposto in 24h → il risultato si dà per buono
        List<Match> toConfirm = matchRepository.findByStatusAndFinishedAtBefore(
                MatchStatus.PENDING_CONFIRMATION, now.minusHours(AUTO_CONFIRM_HOURS));
        for (Match match : toConfirm) {
            match.setStatus(MatchStatus.FINISHED);
            match.setCloseReason(CloseReason.NORMAL);
            // notifiche: confermata in automatico, non c'è più niente da confermare
            notificationService.completeForAll(NotificationType.MATCH_TO_CONFIRM, match.getId());
        }

        // B · l'arbitro non ha deciso in 12h → passa all'admin (resta DISPUTED)
        List<Match> toEscalate = matchRepository.findByStatusAndEscalatedToAdminFalseAndDisputedAtBefore(
                MatchStatus.DISPUTED, now.minusHours(REFEREE_HOURS));
        for (Match match : toEscalate) {
            match.setEscalatedToAdmin(true);
            notificationService.completeForAll(NotificationType.MATCH_DISPUTED, match.getId());
            notificationService.notifyMatchDisputed(match);
        }

        // C · dopo 20h senza risposta → un promemoria, uno solo, a chi non ha ancora confermato
        List<Match> toRemind = new ArrayList<>();
        for (Match match : matchRepository.findByStatusAndReminderSentAtIsNullAndFinishedAtBefore(
                MatchStatus.PENDING_CONFIRMATION, now.minusHours(REMINDER_HOURS))) {
            LocalDateTime deadline = match.getFinishedAt().plusHours(AUTO_CONFIRM_HOURS);
            // già scaduta (la chiude il punto A) oppure è notte e si può aspettare il mattino
            if (!deadline.isAfter(now) || shouldWaitForMorning(now, deadline)) {
                continue;
            }
            long hoursLeft = Math.max(1, Math.round(Duration.between(now, deadline).toMinutes() / 60.0));
            if (!match.isPlayer1Confirmed()) {
                notificationService.remindMatchToConfirm(match.getPlayer1(), match, hoursLeft);
            }
            if (!match.isPlayer2Confirmed()) {
                notificationService.remindMatchToConfirm(match.getPlayer2(), match, hoursLeft);
            }
            match.setReminderSentAt(now);
            toRemind.add(match);
        }

        matchRepository.saveAll(toConfirm);      // UPDATE di tutte le partite cambiate
        matchRepository.saveAll(toEscalate);
        matchRepository.saveAll(toRemind);
    }

    // tra le 22 e le 8 il promemoria aspetta le 8, ma solo se a quell'ora manca ancora almeno un'ora alla scadenza
    static boolean shouldWaitForMorning(LocalDateTime now, LocalDateTime deadline) {
        int hour = now.getHour();
        if (hour >= 8 && hour < 22) {
            return false;
        }
        LocalDateTime morning = now.toLocalDate().atTime(8, 0);
        if (hour >= 22) {
            morning = morning.plusDays(1);
        }
        return !morning.plusHours(1).isAfter(deadline);
    }
}