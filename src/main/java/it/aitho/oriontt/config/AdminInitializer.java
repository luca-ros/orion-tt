package it.aitho.oriontt.config;

import it.aitho.oriontt.entities.Account;
import it.aitho.oriontt.entities.AccountRole;
import it.aitho.oriontt.entities.AccountStatus;
import it.aitho.oriontt.repositories.AccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

// CommandLineRunner: il method run() parte UNA volta, appena l'app è avviata
// Crea l'account ADMIN se nel database non ce n'è nessuno (es. server nuovo con DB vuoto)
@Component
public class AdminInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final AccountRepository accountRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email}")
    private String adminEmail;

    @Value("${app.admin.password}")
    private String adminPassword;

    public AdminInitializer(AccountRepository accountRepository, PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        // c'è già un ADMIN → non faccio niente (succede a ogni avvio dopo il primo)
        if (accountRepository.existsByRole(AccountRole.ADMIN)) {
            return;
        }

        Account admin = new Account();
        admin.setEmail(adminEmail.trim().toLowerCase());
        admin.setPasswordHash(passwordEncoder.encode(adminPassword));   // anche qui: solo l'hash
        admin.setRole(AccountRole.ADMIN);
        admin.setStatus(AccountStatus.APPROVED);
        admin.setFirstName("Admin");
        admin.setLastName("Orion TT");
        accountRepository.save(admin);

        log.info("Account ADMIN creato: {}", admin.getEmail());
    }
}