package it.aitho.oriontt.services;

import it.aitho.oriontt.dto.LoginRequestDTO;
import it.aitho.oriontt.dto.LoginResponseDTO;
import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.AccountStatus;
import it.aitho.oriontt.entities.Player;
import it.aitho.oriontt.repositories.AccountRepository;
import it.aitho.oriontt.repositories.PlayerRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Service
public class AuthService {

    private final AccountRepository accountRepository;
    private final PlayerRepository playerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;

    @Value("${app.jwt.expiration-hours}")
    private long expirationHours;

    public AuthService(AccountRepository accountRepository, PlayerRepository playerRepository,
                       PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder) {
        this.accountRepository = accountRepository;
        this.playerRepository = playerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
    }

    public LoginResponseDTO login(LoginRequestDTO request) {

        // 1. 400 se mancano email o password
        if (request.getEmail() == null || request.getPassword() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email and password are required");
        }
        String email = request.getEmail().trim().toLowerCase();   // stessa sanificazione di register

        // 2. 401 se l'email non esiste, se l'account non ha password, o se la password è sbagliata.
        //    Stesso messaggio in tutti i casi: così chi tenta non scopre quali email sono registrate
        Account account = accountRepository.findByEmail(email).orElse(null);
        if (account == null
                || account.getPasswordHash() == null
                || !passwordEncoder.matches(request.getPassword(), account.getPasswordHash())) {   // confronta con l'HASH
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        // 3. 403 se l'account non è APPROVED (PENDING o REJECTED)
        if (account.getStatus() != AccountStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account not approved");
        }

        return createSession(account);
    }

    // crea il token di un account già verificato
    // lo usano il login, la scelta della password e l'invito al club
    public LoginResponseDTO createSession(Account account) {

        // il player collegato (l'admin può non averlo → null)
        Long playerId = playerRepository.findByAccountId(account.getId())
                .map(Player::getId)    // se c'è, prendo solo l'id
                .orElse(null);

        // il token: chi sei (subject), ruolo, scadenza
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("orion-tt")
                .issuedAt(now)
                .expiresAt(now.plus(expirationHours, ChronoUnit.HOURS))
                .subject(account.getId().toString())            // id dell'account
                .claim("email", account.getEmail())
                .claim("role", account.getRole().name())        // "ADMIN" o "PLAYER"
                .build();

        // firma con HS256 (la stessa chiave che usa il JwtDecoder per verificare)
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();

        return new LoginResponseDTO(token, account.getRole().name(), account.getId(), playerId);
    }
}