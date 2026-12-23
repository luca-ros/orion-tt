package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // le ultime 30 notifiche di UN account, dalla più recente
    // Top30 = LIMIT 30, così l'elenco non cresce all'infinito
    List<Notification> findTop10ByAccountIdOrderByCreatedAtDesc(Long accountId);

    // cerca per id E per proprietario: la notifica di un altro non viene trovata
    Optional<Notification> findByIdAndAccountId(Long id, Long accountId);
}