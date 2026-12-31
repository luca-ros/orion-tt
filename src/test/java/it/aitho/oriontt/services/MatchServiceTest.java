package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.CreateMatchRequestDTO;
import it.aitho.oriontt.dto.UpdateSetRequestDTO;
import it.aitho.oriontt.entities.Club;
import it.aitho.oriontt.entities.Match;
import it.aitho.oriontt.entities.MatchSet;
import it.aitho.oriontt.entities.MatchStatus;
import it.aitho.oriontt.entities.Player;
import it.aitho.oriontt.repositories.MatchRepository;
import it.aitho.oriontt.repositories.MatchSetRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

    // id dell'account loggato (letto dal token nel Controller): nei test è un numero qualsiasi
    private static final Long ACCOUNT_ID = 10L;

    // Repository finto: non tocca il database, decidiamo noi cosa restituisce
    @Mock
    private MatchRepository matchRepository;
    @Mock
    private MatchSetRepository matchSetRepository;
    // PlayerService finto: MatchService lo usa per sapere CHI sta segnando (account → player)
    @Mock
    private PlayerService playerService;
    // NotificationService finto: nei test non si salvano notifiche vere
    @Mock
    private NotificationService notificationService;
    // ClubAccessService finto: nei test i controlli sul club non bloccano niente
    @Mock
    private ClubAccessService clubAccessService;

    // Il Service vero, a cui Mockito passa i mock qui sopra (constructor injection)
    @InjectMocks
    private MatchService matchService;

    // ===== getMatchById =====
    // Caso: id 0 → il Service deve lanciare un 400 Bad Request
    @Test
    void getMatchById_idZero_throwsBadRequest() {
        // assertThrows: verifica che il method lanci proprio questa exception
        ResponseStatusException serviceResponse = assertThrows(ResponseStatusException.class,
                () -> matchService.getMatchById(0L));

        // Controlla che lo status dentro l'exception sia 400
        assertEquals(HttpStatus.BAD_REQUEST, serviceResponse.getStatusCode());
    }

    // Caso: partita inesistente → il Service deve lanciare un 404 Not Found
    @Test
    void getMatchById_notFound_throwsNotFound() {
        // Diciamo al repository finto: se cercano l'id 90, restituisci un Optional vuoto
        when(matchRepository.findById(90L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.getMatchById(90L));

        // Controlla che lo status sia 404
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // Caso: partita esistente → il Service deve restituirla
    @Test
    void getMatchById_found_returnsMatch() {
        // Creiamo una partita finta con id 1
        Match match = new Match();
        match.setId(1L);

        // Il repository finto la restituisce quando cercano l'id 1
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));

        // Chiamiamo il Service vero
        Match result = matchService.getMatchById(1L);

        // Controlla che sia proprio la partita con id 1
        assertEquals(1L, result.getId());
    }

    // Helper: partita finta con id 1 in stato SCHEDULED
    private Match getMatchMock() {
        // crea un nuovo oggetto Match, ancora vuoto
        Match match = new Match();
        // setter: imposta l'id della partita a 1
        match.setId(1L);
        // setter: la partita parte SCHEDULED, cioè non ancora iniziata
        match.setStatus(MatchStatus.SCHEDULED);
        // restituisce la partita pronta a chi chiama getMatchMock()
        return match;
    }

    // Helper: player finto con l'id indicato
    private Player getPlayerMock(Long id) {
        Player player = new Player();
        player.setId(id);
        return player;
    }

    // Helper: partita IN_PROGRESS tra player 1 e player 2, con i set 1 e 2 vinti dal player 1
    // e il set 3 aperto (0-0) → il prossimo set vinto dal player 1 chiude la partita
    private Match getMatchOnLastSetMock(Player player1, Player player2) {
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        match.setPlayer1(player1);
        match.setPlayer2(player2);

        MatchSet set1 = new MatchSet();
        set1.setSetNumber(1);
        set1.setPlayer1Points(11);
        set1.setPlayer2Points(5);

        MatchSet set2 = new MatchSet();
        set2.setSetNumber(2);
        set2.setPlayer1Points(11);
        set2.setPlayer2Points(8);

        // set aperto: è il set 3, ancora 0-0
        MatchSet openSet = new MatchSet();
        openSet.setSetNumber(3);
        openSet.setPlayer1Points(0);
        openSet.setPlayer2Points(0);

        // tutti e 3 i set nella lista della partita (il for del blocco 6 li conta tutti)
        match.getMatchSets().add(set1);
        match.getMatchSets().add(set2);
        match.getMatchSets().add(openSet);
        return match;
    }

    // ===== startMatch =====
    // Test del metodo che avvia una partita (POST /api/matches/{id}/start)

    //  1. match inesistente → eccezione 404 NOT_FOUND
    @Test
    void startMatch_whenMatchNotFound_throwsException() {
        // Arrange: il Repository finto non trova nessuna partita con id 1
        when(matchRepository.findById(1L)).thenReturn(Optional.empty());
        // Act + Assert: startMatch deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.startMatch(1L));
        // Assert: lo status dentro l'eccezione deve essere 404 NOT_FOUND
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  2. match non SCHEDULED (IN_PROGRESS o FINISHED) → eccezione 409 Conflict
    @Test
    void startMatch_whenMatchNotScheduled_throwsConflict() {
        // Arrange: il Repository finto trova la partita con id 1 status: IN_PROGRESS
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // Act + Assert: startMatch deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.startMatch(1L));
        // Assert: lo status dentro l'eccezione deve essere 409 CONFLICT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  3. match SCHEDULED → status diventa IN_PROGRESS e viene creato il set 1 (0-0)
    @Test
    void startMatch_whenMatchScheduled_setsInProgressAndCreatesFirstSet() {
        // Arrange: il Repository finto trova la partita con id 1 in stato SCHEDULED
        Match match = getMatchMock();

        // 1. il Service cerca la partita → la trova
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // 2. il Service salva la partita → restituisce la stessa partita
        when(matchRepository.save(any(Match.class))).thenReturn(match);

        // ACT
        // Chiamiamo il Service vero
        Match result = matchService.startMatch(1L);

        // Assert: mi aspetto IN_PROGRESS, controllo lo status reale del risultato
        assertEquals(MatchStatus.IN_PROGRESS, result.getStatus());
        // Controllo che il Repository dei set abbia ricevuto un save(...)
        verify(matchSetRepository).save(any(MatchSet.class));
    }

    // ===== updateSet =====
    // Test del metodo che salva il punteggio di un set finito (PATCH /api/matches/{id}/sets/{setNumber})
    // 4° parametro ACCOUNT_ID = chi sta segnando i punti
    // nei test che si fermano PRIMA del blocco 7 non stubbo playerService: il mock restituisce null
    // e "scorer" non viene mai usato (con MockitoExtension uno stub inutile farebbe fallire il test)

    // --- casi di errore ---

    //  1. match inesistente → 404 NOT_FOUND (arriva da getMatchById)
    @Test
    void updateSet_whenMatchNotFound_throwsNotFound() {
        // Arrange: il Repository finto non trova nessuna partita con id 1
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);
        when(matchRepository.findById(1L)).thenReturn(Optional.empty());
        // Act + Assert: updateSet deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));
        // Assert: lo status dentro l'eccezione deve essere 404 NOT_FOUND
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  2. match non IN_PROGRESS (SCHEDULED, PENDING_CONFIRMATION, FINISHED, CANCELLED) → 409 CONFLICT
    @Test
    void updateSet_whenMatchNotInProgress_throwsConflict() {
        // Arrange: il Repository finto trova la partita con id 1 status: FINISHED
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);
        Match match = getMatchMock();
        match.setStatus(MatchStatus.FINISHED);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // Act + Assert: updateSet deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));
        // Assert: lo status dentro l'eccezione deve essere 409 CONFLICT
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  3. punti mancanti o negativi (es. null, -1) → 400 BAD_REQUEST
    @Test
    void updateSet_whenPointsMissingOrNegative_throwsBadRequest() {
        // Arrange: il Repository finto trova la partita con status: IN_PROGRESS
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(-1, 11);
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // Act: updateSet deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));
        // Assert: lo status dentro l'eccezione deve essere 400 BAD_REQUEST
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  4. punteggio che viola la regola (es. 5-3, 11-10, 13-10) → 400 BAD_REQUEST
    @Test
    void updateSet_whenScoreBreaksRules_throwsBadRequest() {
        // Arrange: il Repository finto trova la partita con status: IN_PROGRESS
        // 12-9: sopra l'11 la differenza deve essere esattamente 2 → punteggio non valido
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(12, 9);
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // Act: updateSet deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));
        // Assert: lo status dentro l'eccezione deve essere 400 BAD_REQUEST
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        //           ↑ atteso               ↑ attuale (letto dall'eccezione)
    }

    //  5. nessun set aperto trovato → 404 NOT_FOUND
    @Test
    void updateSet_whenOpenSetNotFound_throwsNotFound() {
        // Arrange: partita IN_PROGRESS trovata, punteggio valido
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));

        // il Repository dei set non trova nessun set aperto per la partita 1 → scatola vuota
        when(matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(1L))
                .thenReturn(Optional.empty());

        // Act: updateSet deve LANCIARE l'exception (si ferma al blocco 4)
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));

        // Assert: lo status dentro l'eccezione deve essere 404 NOT_FOUND
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    //  6. setNumber dell'URL diverso dal set aperto → 409 CONFLICT
    @Test
    void updateSet_whenSetNumberNotCurrent_throwsConflict() {
        // Arrange: partita IN_PROGRESS trovata, punteggio valido
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);
        MatchSet openSet = new MatchSet();
        // set aperto = 2, ma nell'URL chiedo il set 1 → non è il set corrente
        openSet.setSetNumber(2);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));

        //  il Repository trova un set aperto per la partita 1 → piena
        when(matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(1L))
                .thenReturn(Optional.of(openSet));

        // Act: updateSet deve LANCIARE l'exception
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.updateSet(1L, 1, request, ACCOUNT_ID));

        // Assert: lo status dentro l'eccezione deve essere 409
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    // --- casi felici ---

    //  7. set vinto, partita non decisa → crea il set successivo
    @Test
    void updateSet_whenSetWonAndMatchNotOver_createsNextSet() {
        // Arrange
        // Body: il set 1 finisce 11-7 → lo vince il player 1
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);

        // partita in corso
        Match match = getMatchMock();
        match.setStatus(MatchStatus.IN_PROGRESS);

        // set aperto: è il set 1, ancora 0-0
        MatchSet openSet = new MatchSet();
        openSet.setSetNumber(1);
        openSet.setPlayer1Points(0);
        openSet.setPlayer2Points(0);

        // lo stesso oggetto openSet va anche nella lista della partita,
        // così il for del blocco 6 lo conta dopo che il Service gli ha scritto 11-7
        match.getMatchSets().add(openSet);

        // 1. il Service cerca la partita → la trova
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // 2. il Service cerca il set aperto → trova openSet
        when(matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(1L))
                .thenReturn(Optional.of(openSet));
        // 3. il Service salva la partita → restituisce la stessa partita (altrimenti null)
        when(matchRepository.save(any(Match.class))).thenReturn(match);

        // Act: chiamata normale, nessuna eccezione attesa
        Match result = matchService.updateSet(1L, 1, request, ACCOUNT_ID);

        // Assert
        // 1. il set 1 ha ricevuto il punteggio dal Body
        assertEquals(11, openSet.getPlayer1Points());
        assertEquals(7, openSet.getPlayer2Points());

        // 2. la partita NON è finita: 1 set vinto, nessuno a 3
        assertEquals(MatchStatus.IN_PROGRESS, result.getStatus());

        // 3. nella lista ora ci sono 2 set: il set 1 chiuso + il nuovo set 2
        assertEquals(2, result.getMatchSets().size());

        // 4. il nuovo set è il numero 2, vuoto (0-0)
        MatchSet nextSet = result.getMatchSets().get(1);   // get(1) = secondo elemento (si parte da 0)
        assertEquals(2, nextSet.getSetNumber());
        assertEquals(0, nextSet.getPlayer1Points());
        assertEquals(0, nextSet.getPlayer2Points());

        // 5. save sul Repository dei set chiamato 2 volte: UPDATE del set 1 + INSERT del set 2
        verify(matchSetRepository, times(2)).save(any(MatchSet.class));
    }

    //  8. 3° set vinto, chiuso da player1 → PENDING_CONFIRMATION + winner + conferma automatica di player1
    @Test
    void updateSet_whenSetWinsMatch_closedByPlayer1_pendingWithPlayer1Confirmed() {
        // Arrange
        Player player1 = getPlayerMock(1L);
        Player player2 = getPlayerMock(2L);
        Match match = getMatchOnLastSetMock(player1, player2);
        MatchSet openSet = match.getMatchSets().get(2);   // il set 3, ancora aperto

        // Body: il set 3 finisce 11-7 → lo vince il player 1 (che arriva a 3 set)
        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);

        // 1. il Service cerca la partita → la trova
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // 2. chi sta segnando? l'account ACCOUNT_ID è il player 1 (uno dei due giocatori)
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(player1);
        // 3. il Service cerca il set aperto → trova il set 3
        when(matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(1L))
                .thenReturn(Optional.of(openSet));
        // 4. il Service salva la partita → restituisce la stessa partita
        when(matchRepository.save(any(Match.class))).thenReturn(match);

        // Act: chiamata normale, nessuna eccezione attesa (URL: set 3)
        Match result = matchService.updateSet(1L, 3, request, ACCOUNT_ID);

        // Assert
        // 1. partita NON ancora FINISHED: aspetta la conferma
        assertEquals(MatchStatus.PENDING_CONFIRMATION, result.getStatus());

        // 2. il vincitore è già salvato: il player 1
        assertEquals(player1, result.getWinner());

        // 3. chi ha chiuso è il player 1 → la SUA conferma è automatica, quella del player 2 no
        assertEquals(player1, result.getClosedBy());
        assertTrue(result.isPlayer1Confirmed());
        assertFalse(result.isPlayer2Confirmed());

        // 4. NESSUN set nuovo creato: la lista resta di 3 set
        assertEquals(3, result.getMatchSets().size());

        // 5. save sui set chiamato 1 sola volta: solo l'UPDATE del set 3, niente INSERT
        verify(matchSetRepository, times(1)).save(any(MatchSet.class));
    }

    //  9. 3° set vinto, chiuso da un arbitro ESTERNO → PENDING_CONFIRMATION, nessuna conferma automatica
    @Test
    void updateSet_whenSetWinsMatch_closedByExternalReferee_noAutomaticConfirmation() {
        // Arrange
        Player player1 = getPlayerMock(1L);
        Player player2 = getPlayerMock(2L);
        Player referee = getPlayerMock(8L);                // non è né player1 né player2
        Match match = getMatchOnLastSetMock(player1, player2);
        MatchSet openSet = match.getMatchSets().get(2);

        UpdateSetRequestDTO request = new UpdateSetRequestDTO(11, 7);

        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // chi sta segnando è l'arbitro esterno
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(referee);
        when(matchSetRepository.findTopByMatchIdOrderBySetNumberDesc(1L))
                .thenReturn(Optional.of(openSet));
        when(matchRepository.save(any(Match.class))).thenReturn(match);

        // Act
        Match result = matchService.updateSet(1L, 3, request, ACCOUNT_ID);

        // Assert: in attesa, chiusa dall'arbitro, devono confermare TUTTI E DUE
        assertEquals(MatchStatus.PENDING_CONFIRMATION, result.getStatus());
        assertEquals(referee, result.getClosedBy());
        assertFalse(result.isPlayer1Confirmed());
        assertFalse(result.isPlayer2Confirmed());
    }

    @Test
    void rejectMatch_whenClosedByPlayer_setsDisputedAndEscalatesToAdmin() {
        // Arrange
        Player player1 = getPlayerMock(1L);
        Player player2 = getPlayerMock(2L);

        Match match = getMatchMock();                          // id 1, parte SCHEDULED
        match.setStatus(MatchStatus.PENDING_CONFIRMATION);     // aspetta le conferme → il blocco 3 non lancia 409
        match.setPlayer1(player1);
        match.setPlayer2(player2);
        match.setClosedBy(player1);                            // ha chiuso un GIOCATORE → niente arbitro terzo
        match.setWinner(player1);                              // vincitore calcolato dai set: deve RESTARE
        match.setPlayer1Confirmed(true);                       // chi ha chiuso ha già confermato

        // 1. when → findById(1L) restituisce la partita
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // 2. when → chi rifiuta? getPlayerByAccountIdOrThrow(ACCOUNT_ID) restituisce ???
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(player2);
        // 3. when → save restituisce la stessa partita
        when(matchRepository.save(any(Match.class))).thenReturn(match);
        // Act: chiamo il Service VERO (matchService) sulla partita 1, come l'account ACCOUNT_ID (= player2)
        Match result = matchService.rejectMatch(1L, ACCOUNT_ID);

        // Assert
        // 1. la partita è contestata
        assertEquals(MatchStatus.DISPUTED, result.getStatus());

        // 2. ha chiuso un giocatore → decide l'admin
        assertTrue(result.isEscalatedToAdmin());

        // 3. chi ha rifiutato è il player 2
        assertEquals(player2, result.getDisputedBy());

        // 4. il vincitore NON è stato cancellato
        assertNotNull(result.getWinner());
    }

    // Caso: chi ha già confermato prova a rifiutare → 409, e nessuno viene avvisato
    @Test
    void rejectMatch_whenAlreadyConfirmed_throwsConflict() {
        // Arrange: player1 ha chiuso la partita, quindi ha già confermato
        Player player1 = getPlayerMock(1L);
        Player player2 = getPlayerMock(2L);

        Match match = getMatchMock();
        match.setStatus(MatchStatus.PENDING_CONFIRMATION);
        match.setPlayer1(player1);
        match.setPlayer2(player2);
        match.setPlayer1Confirmed(true);

        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        // chi rifiuta è player1, quello che ha già confermato
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(player1);

        // Act
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.rejectMatch(1L, ACCOUNT_ID));

        // Assert: 409, la partita non cambia stato e la notifica non parte
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        assertEquals(MatchStatus.PENDING_CONFIRMATION, match.getStatus());
        verify(notificationService, never()).notifyMatchDisputed(any());
    }

    // ===== cancelMatch =====

    // Helper: partita tra player 1 e player 2, creata da player 3 (arbitro), nello stato indicato
    private Match getMatchToCancelMock(MatchStatus status) {
        Match match = getMatchMock();
        match.setStatus(status);
        match.setPlayer1(getPlayerMock(1L));
        match.setPlayer2(getPlayerMock(2L));
        match.setCreatedBy(getPlayerMock(3L));
        return match;
    }

    // Caso: annulla player1, player2 o chi l'ha creata (3), da iniziare o in corso → CANCELLED
    @ParameterizedTest
    @CsvSource({"1,SCHEDULED", "2,SCHEDULED", "3,SCHEDULED", "1,IN_PROGRESS", "2,IN_PROGRESS", "3,IN_PROGRESS"})
    void cancelMatch_byPlayerOrCreator_setsCancelled(Long playerId, MatchStatus status) {
        // Arrange
        Match match = getMatchToCancelMock(status);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(getPlayerMock(playerId));
        when(matchRepository.save(match)).thenReturn(match);

        // Act
        Match result = matchService.cancelMatch(1L, ACCOUNT_ID);

        // Assert
        assertEquals(MatchStatus.CANCELLED, result.getStatus());
        assertNull(result.getWinner());
    }

    // Caso: un altro giocatore del club (4) → 403, la partita non cambia
    @Test
    void cancelMatch_byOtherPlayer_throwsForbidden() {
        Match match = getMatchToCancelMock(MatchStatus.IN_PROGRESS);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(getPlayerMock(4L));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.cancelMatch(1L, ACCOUNT_ID));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals(MatchStatus.IN_PROGRESS, match.getStatus());
        verify(matchRepository, never()).save(any());
    }

    // Caso: partita vecchia, senza creatore → 403 per gli altri, non un 500
    @Test
    void cancelMatch_withoutCreator_throwsForbidden() {
        Match match = getMatchToCancelMock(MatchStatus.SCHEDULED);
        match.setCreatedBy(null);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(getPlayerMock(4L));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.cancelMatch(1L, ACCOUNT_ID));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    // Caso: partita già chiusa → 409, anche se a chiederlo è un giocatore
    @ParameterizedTest
    @EnumSource(value = MatchStatus.class, names = {"PENDING_CONFIRMATION", "DISPUTED", "FINISHED", "CANCELLED"})
    void cancelMatch_whenClosed_throwsConflict(MatchStatus status) {
        Match match = getMatchToCancelMock(status);
        when(matchRepository.findById(1L)).thenReturn(Optional.of(match));
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(getPlayerMock(1L));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.cancelMatch(1L, ACCOUNT_ID));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(matchRepository, never()).save(any());
    }

    // ===== createMatch: data =====

    // Helper: richiesta di partita giocata N giorni fa (negativo = nei prossimi giorni)
    private CreateMatchRequestDTO getRequestMock(int daysAgo) {
        ZoneId rome = ZoneId.of("Europe/Rome");
        Date date = Date.from(LocalDate.now(rome).minusDays(daysAgo).atTime(12, 0).atZone(rome).toInstant());
        return new CreateMatchRequestDTO(1L, 2L, date);
    }

    // Caso: domani (-1) oppure 8 giorni fa → 400
    @ParameterizedTest
    @ValueSource(ints = {-1, 8})
    void createMatch_dateOutOfRange_throwsBadRequest(int daysAgo) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> matchService.createMatch(getRequestMock(daysAgo), ACCOUNT_ID));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(matchRepository, never()).save(any());
    }

    // Caso: oggi (0) e 7 giorni fa, i due limiti compresi → partita salvata con chi l'ha creata
    @ParameterizedTest
    @ValueSource(ints = {0, 7})
    void createMatch_dateInRange_savesCreator(int daysAgo) {
        Player creator = getPlayerMock(3L);
        when(playerService.getPlayerByAccountIdOrThrow(ACCOUNT_ID)).thenReturn(creator);
        Club club = new Club();
        when(clubAccessService.clubOf(ACCOUNT_ID)).thenReturn(club);
        when(matchRepository.save(any(Match.class))).thenAnswer(call -> call.getArgument(0));

        matchService.createMatch(getRequestMock(daysAgo), ACCOUNT_ID);

        // ArgumentCaptor: cattura la partita passata a save, così ne controllo i campi
        ArgumentCaptor<Match> saved = ArgumentCaptor.forClass(Match.class);
        verify(matchRepository).save(saved.capture());
        assertEquals(creator, saved.getValue().getCreatedBy());
        assertEquals(club, saved.getValue().getClub());   // il club in cui si gioca
        assertEquals(MatchStatus.SCHEDULED, saved.getValue().getStatus());
    }

    // ===== promemoria della conferma =====

    // helper: partita chiusa dal giocatore 1 (ha già confermato), il giocatore 2 deve ancora rispondere
    private Match getMatchWaitingForPlayer2(LocalDateTime finishedAt) {
        Player player1 = new Player();
        player1.setId(1L);
        Player player2 = new Player();
        player2.setId(2L);
        Match match = new Match();
        match.setId(1L);
        match.setPlayer1(player1);
        match.setPlayer2(player2);
        match.setStatus(MatchStatus.PENDING_CONFIRMATION);
        match.setFinishedAt(finishedAt);
        match.setPlayer1Confirmed(true);
        return match;
    }

    // Caso: manca meno di un'ora alla conferma automatica → promemoria solo a chi non ha confermato
    @Test
    void processExpiredMatches_oneHourLeft_remindsOnlyWhoHasNotConfirmed() {
        Match match = getMatchWaitingForPlayer2(LocalDateTime.now().minusHours(23).minusMinutes(10));
        when(matchRepository.findByStatusAndReminderSentAtIsNullAndFinishedAtBefore(
                eq(MatchStatus.PENDING_CONFIRMATION), any())).thenReturn(List.of(match));

        matchService.processExpiredMatches();

        verify(notificationService).remindMatchToConfirm(match.getPlayer2(), match, 1L);
        verify(notificationService, never()).remindMatchToConfirm(eq(match.getPlayer1()), any(), anyLong());
        assertNotNull(match.getReminderSentAt());   // così al giro dopo non ne parte un altro
    }

    // Caso: 24 ore già passate → la partita si conferma da sola, il promemoria non serve più
    @Test
    void processExpiredMatches_alreadyExpired_sendsNoReminder() {
        Match match = getMatchWaitingForPlayer2(LocalDateTime.now().minusHours(25));
        when(matchRepository.findByStatusAndReminderSentAtIsNullAndFinishedAtBefore(
                eq(MatchStatus.PENDING_CONFIRMATION), any())).thenReturn(List.of(match));

        matchService.processExpiredMatches();

        verify(notificationService, never()).remindMatchToConfirm(any(), any(), anyLong());
    }

    // Caso: di notte si aspettano le 8, ma non se la scadenza arriva prima delle 9
    @ParameterizedTest
    @CsvSource({
            "2026-12-30T15:00, 2026-12-30T19:00, false",   // giorno → subito
            "2026-12-30T07:00, 2026-12-30T11:00, true",    // mattina presto, c'è tempo → aspetta le 8
            "2026-12-30T07:00, 2026-12-30T08:30, false",   // scade alle 8:30 → subito
            "2026-12-30T23:00, 2026-12-31T03:00, false",   // scade di notte → subito
    })
    void shouldWaitForMorning(LocalDateTime now, LocalDateTime deadline, boolean expected) {
        assertEquals(expected, MatchService.shouldWaitForMorning(now, deadline));
    }
}
