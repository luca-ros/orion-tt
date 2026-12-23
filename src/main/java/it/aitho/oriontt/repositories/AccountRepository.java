package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.AccountRole;
import it.aitho.oriontt.entities.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    boolean existsByEmail(String email);
    List<Account> findByStatus(AccountStatus status);
    // login: cerco l'account per email (Optional: può non esistere)
    Optional<Account> findByEmail(String email);

    // avvio: esiste già almeno un ADMIN?
    boolean existsByRole(AccountRole role);

    // esiste un account con questa tessera che NON sia quello con questo id?
    // → SELECT ... WHERE fitet_card_number = ? AND id <> ?
    boolean existsByFitetCardNumberAndIdNot(String fitetCardNumber, Long id);

    // SELECT ... WHERE fitet_card_number = ? → usato all'iscrizione (l'account non ha ancora un id)
    boolean existsByFitetCardNumber(String fitetCardNumber);

    // tutti gli account con quel ruolo → serve per avvisare gli admin
    List<Account> findByRole(AccountRole role);
}
