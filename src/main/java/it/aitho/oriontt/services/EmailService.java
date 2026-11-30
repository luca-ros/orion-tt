package it.aitho.oriontt.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

// Per ora NON invia email vere: scrive in console cosa invierebbe.
// Domani: stessa class, dentro useremo Spring Mail → AccountService non cambia.
@Service
public class EmailService {

    // Logger: scrive messaggi nella console di IntelliJ (meglio di System.out.println)
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    public void sendApprovalEmail(String to, String firstName, String password) {
        // TODO: invio vero con Spring Mail
        log.info("[EMAIL] a {}: Ciao {}, il tuo account Orion TT è stato approvato. Password: {}", to, firstName, password);
    }

    public void sendRejectionEmail(String to, String firstName) {
        // TODO: invio vero con Spring Mail
        log.info("[EMAIL] a {}: Ciao {}, la tua richiesta di iscrizione a Orion TT non è stata approvata.", to, firstName);
    }
}