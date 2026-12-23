package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Notification;
import it.aitho.oriontt.entities.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // tutte quelle ANCORA DA FARE di un account, dalla più recente
    // nessun limite: non se ne deve perdere nessuna
    List<Notification> findByAccountIdAndReadAtIsNullOrderByCreatedAtDesc(Long accountId);

    // le ultime 10 GIÀ FATTE di un account
    // Top10 = LIMIT 10, così l'elenco non cresce all'infinito
    List<Notification> findTop10ByAccountIdAndReadAtIsNotNullOrderByReadAtDesc(Long accountId);

    // cerca per id E per proprietario: la notifica di un altro non viene trovata
    Optional<Notification> findByIdAndAccountId(Long id, Long accountId);

    // ancora da fare per un evento, di TUTTI gli account avvisati
    // es. MATCH_DISPUTED + partita 44
    List<Notification> findByTypeAndReferenceIdAndReadAtIsNull(NotificationType type, Long referenceId);

    // ancora da fare per un evento, di UN solo account
    List<Notification> findByAccountIdAndTypeAndReferenceIdAndReadAtIsNull(
            Long accountId, NotificationType type, Long referenceId);
}