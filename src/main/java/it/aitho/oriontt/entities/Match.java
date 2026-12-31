package it.aitho.oriontt.entities;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "matches") // la tabella sta nel database orion_tt su MySQL
public class Match {

    // Chiave primaria, generata dal database (auto increment)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // la colonna player_1_id contiene l'id della tabella players
    @ManyToOne
    @JoinColumn(name = "player_1_id")
    private Player player1;

    @ManyToOne
    @JoinColumn(name = "player_2_id")
    private Player player2;

    // @OrderBy: set sempre in ordine 1, 2, 3... (la correzione dell'admin si basa sulla posizione nella lista)
    @OneToMany(mappedBy = "match")
    @OrderBy("setNumber ASC")
    private List<MatchSet> matchSets = new ArrayList<>();

    // vincitore: si salva quando si chiude l'ultimo set (stato PENDING_CONFIRMATION)
    // resta NULL finché si gioca e nelle partite CANCELLED
    @ManyToOne
    @JoinColumn(name = "winner_id")
    private Player winner;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    // EnumType.STRING: nel DB si salva il nome dello stato (es. "FINISHED"), non la posizione
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private MatchStatus status;

    @Column(name = "planned_date")
    private Date plannedDate;

    // chi ha chiuso l'ultimo set: uno dei due giocatori oppure un arbitro esterno
    // la colonna closed_by_player_id contiene l'id della tabella players
    @ManyToOne
    @JoinColumn(name = "closed_by_player_id")
    private Player closedBy;

    @ManyToOne
    @JoinColumn(name = "created_by_player_id")
    private Player createdBy;

    // il club in cui si è giocata: si salva alla creazione e non cambia più, anche se un giocatore cambia club
    // NULL se chi l'ha creata non aveva un club, o se il club è stato chiuso
    @ManyToOne
    @JoinColumn(name = "club_id")
    private Club club;


    // conferma del risultato da parte di player1 (true = ha confermato)
    @Column(name = "player_1_confirmed")
    private boolean player1Confirmed;

    // conferma del risultato da parte di player2 (true = ha confermato)
    // quando sono true tutte e due → la partita passa in FINISHED
    @Column(name = "player_2_confirmed")
    private boolean player2Confirmed;

    // quando un giocatore ha rifiutato → parte il timer di 12h dell'arbitro
    // NULL finché la partita non è contestata
    @Column(name = "disputed_at")
    private LocalDateTime disputedAt;

    // quando è partito il promemoria della conferma (null = non ancora): se ne manda uno solo
    @Column(name = "reminder_sent_at")
    private LocalDateTime reminderSentAt;

    // chi deve decidere la contestazione: false = arbitro terzo, true = admin
    @Column(name = "escalated_to_admin")
    private boolean escalatedToAdmin;

    // il giocatore che ha rifiutato il risultato (tracciabilità)
    @ManyToOne
    @JoinColumn(name = "disputed_by_player_id")
    private Player disputedBy;

    // come si è chiusa la partita (NULL finché non è chiusa con una decisione)
    @Enumerated(EnumType.STRING)
    @Column(name = "close_reason")
    private CloseReason closeReason;

    // chi ha deciso la contestazione: id dell'ACCOUNT (arbitro o admin) → tracciabilità
    @Column(name = "resolved_by_account_id")
    private Long resolvedByAccountId;

    // quando è stata decisa
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;


    // costruttore vuoto: serve a JPA/Hibernate per creare l'oggetto Match
    // quando legge una riga dalla tabella matches
    public Match() {
    }


    public Date getPlannedDate() {
        return plannedDate;
    }

    public void setPlannedDate(Date plannedDate) {
        this.plannedDate = plannedDate;
    }


    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Player getPlayer1() {
        return player1;
    }

    public void setPlayer1(Player player1) {
        this.player1 = player1;
    }

    public Player getPlayer2() {
        return player2;
    }

    public void setPlayer2(Player player2) {
        this.player2 = player2;
    }

    public Player getWinner() {
        return winner;
    }

    public void setWinner(Player winner) {
        this.winner = winner;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public List<MatchSet> getMatchSets() {
        return matchSets;
    }

    public void setMatchSets(List<MatchSet> matchSets) {
        this.matchSets = matchSets;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    public Player getClosedBy() {
        return closedBy;
    }

    public void setClosedBy(Player closedBy) {
        this.closedBy = closedBy;
    }

    public Player getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(Player createdBy) {
        this.createdBy = createdBy;
    }

    public Club getClub() {
        return club;
    }

    public void setClub(Club club) {
        this.club = club;
    }

    // per i boolean il getter si chiama "is...", non "get..."
    public boolean isPlayer1Confirmed() {
        return player1Confirmed;
    }

    public void setPlayer1Confirmed(boolean player1Confirmed) {
        this.player1Confirmed = player1Confirmed;
    }

    public boolean isPlayer2Confirmed() {
        return player2Confirmed;
    }

    public void setPlayer2Confirmed(boolean player2Confirmed) {
        this.player2Confirmed = player2Confirmed;
    }

    public LocalDateTime getReminderSentAt() {
        return reminderSentAt;
    }

    public void setReminderSentAt(LocalDateTime reminderSentAt) {
        this.reminderSentAt = reminderSentAt;
    }

    public LocalDateTime getDisputedAt() {
        return disputedAt;
    }

    public void setDisputedAt(LocalDateTime disputedAt) {
        this.disputedAt = disputedAt;
    }

    public boolean isEscalatedToAdmin() {
        return escalatedToAdmin;
    }

    public void setEscalatedToAdmin(boolean escalatedToAdmin) {
        this.escalatedToAdmin = escalatedToAdmin;
    }

    public Player getDisputedBy() {
        return disputedBy;
    }

    public void setDisputedBy(Player disputedBy) {
        this.disputedBy = disputedBy;
    }

    public CloseReason getCloseReason() {
        return closeReason;
    }

    public void setCloseReason(CloseReason closeReason) {
        this.closeReason = closeReason;
    }

    public Long getResolvedByAccountId() {
        return resolvedByAccountId;
    }

    public void setResolvedByAccountId(Long resolvedByAccountId) {
        this.resolvedByAccountId = resolvedByAccountId;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    // ===== Conteggio set vinti (usato da MatchService e PlayerService) =====
    // nomi senza "get" davanti: così JPA e Jackson non li scambiano per campi da salvare/mostrare

    // set vinti da player1
    public int countSetsWonByPlayer1() {
        return countSetsWon(true);
    }

    // set vinti da player2
    public int countSetsWonByPlayer2() {
        return countSetsWon(false);
    }

    // private: la logica vera, scritta UNA volta
    private int countSetsWon(boolean forPlayer1) {
        int count = 0;
        for (MatchSet set : matchSets) {
            int p1 = set.getPlayer1Points();
            int p2 = set.getPlayer2Points();
            if (p1 == p2) {
                continue;                          // set aperto (0-0): non lo ha vinto nessuno
            }
            boolean player1WonSet = p1 > p2;
            if (player1WonSet == forPlayer1) {     // il vincitore del set è quello che sto contando?
                count++;
            }
        }
        return count;
    }
}
