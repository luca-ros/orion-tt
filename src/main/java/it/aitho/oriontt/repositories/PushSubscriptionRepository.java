package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    // tutti i telefoni di un account
    List<PushSubscription> findByAccountId(Long accountId);

    // un telefono, di chiunque sia
    Optional<PushSubscription> findByEndpoint(String endpoint);

    // un telefono, solo se è di questo account
    Optional<PushSubscription> findByEndpointAndAccountId(String endpoint, Long accountId);
}
