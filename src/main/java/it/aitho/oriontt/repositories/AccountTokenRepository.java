package it.aitho.oriontt.repositories;

import it.aitho.oriontt.entities.AccountToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccountTokenRepository extends JpaRepository<AccountToken, Long> {

    // dal link: si cerca l'hash, il codice vero non è nel DB
    Optional<AccountToken> findByTokenHash(String tokenHash);

    // link ancora utilizzabili di un account → si spengono tutti quando la password è scelta
    List<AccountToken> findByAccountIdAndUsedAtIsNull(Long accountId);

    // ha già ricevuto un link dopo "limit"? → evita email a raffica
    boolean existsByAccountIdAndCreatedAtAfter(Long accountId, LocalDateTime limit);
}
