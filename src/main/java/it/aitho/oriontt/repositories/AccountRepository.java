package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.AccountStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AccountRepository extends JpaRepository<Account, Long> {
    boolean existsByEmail(String email);
    List<Account> findByStatus(AccountStatus status);
}
