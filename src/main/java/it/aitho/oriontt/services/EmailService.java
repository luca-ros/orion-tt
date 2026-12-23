package it.aitho.oriontt.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

// Invio delle email ai giocatori.
// app.mail.enabled = false (in locale) → scrive solo in console cosa invierebbe
// app.mail.enabled = true  (sul server) → invio vero via SMTP con Spring Mail
// AccountService NON cambia: chiama sempre sendApprovalEmail / sendRejectionEmail
@Service
public class EmailService {

    // Logger: scrive messaggi nella console (e nei log di Docker)
    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    // JavaMailSender: lo crea Spring Boot leggendo le spring.mail.* di application.properties
    private final JavaMailSender mailSender;

    // @Value: legge il valore da application.properties
    @Value("${app.mail.enabled}")
    private boolean enabled;

    @Value("${app.mail.from}")
    private String from;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    // constructor injection: Spring passa il JavaMailSender
    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendApprovalEmail(String to, String firstName, String password) {
        String text = "Ciao " + firstName + ",\n\n"
                + "la tua iscrizione a Orion TT è stata approvata!\n\n"
                + "Accedi da qui: " + frontendUrl + "\n"
                + "Email: " + to + "\n"
                + "Password: " + password + "\n\n"
                + "A presto al tavolo,\nOrion TT";
        send(to, "Orion TT - iscrizione approvata", text);
    }

    public void sendRejectionEmail(String to, String firstName) {
        String text = "Ciao " + firstName + ",\n\n"
                + "la tua richiesta di iscrizione a Orion TT non è stata approvata.\n"
                + "Per informazioni contatta il tuo club.\n\n"
                + "Orion TT";
        send(to, "Orion TT - richiesta di iscrizione", text);
    }

    // link per scegliere la password: prima iscrizione o password dimenticata
    // il codice sta dopo #: il browser non lo manda al server che ospita il frontend, quindi non finisce nei suoi log
    public void sendPasswordLinkEmail(String to, String firstName, String token) {
        String text = "Ciao " + firstName + ",\n\n"
                + "apri questo link per scegliere la password di Orion TT:\n"
                + frontendUrl + "/#password=" + token + "\n\n"
                + "Vale 24 ore e si usa una volta sola.\n"
                + "Se non l'hai chiesto tu, ignora questa email.\n\n"
                + "Orion TT";
        send(to, "Orion TT - scegli la password", text);
    }

    // invito personale al club: chi apre il link entra senza altre conferme
    public void sendClubInvitationEmail(String to, String invitedBy, String clubName, String token) {
        String text = "Ciao,\n\n"
                + invitedBy + " ti invita in " + clubName + " su Orion TT, l'app per segnare le partite "
                + "e vedere la classifica del club.\n\n"
                + "Accetta l'invito da qui:\n"
                + frontendUrl + "/#invite=" + token + "\n\n"
                + "Il link è personale, vale 7 giorni e si usa una volta sola.\n"
                + "Se non conosci chi ti invita, ignora questa email.\n\n"
                + "Orion TT";
        send(to, "Orion TT - invito in " + clubName, text);
    }

    // private: un solo punto che decide console o invio vero (usato dai due method sopra)
    private void send(String to, String subject, String text) {

        // nome del club scritto dagli utenti: l'oggetto di un'email deve stare su una riga sola
        subject = subject.replaceAll("[\\r\\n]+", " ");

        // in locale: niente invio, solo console (così la password la vedi per i test)
        if (!enabled) {
            log.info("[EMAIL disattivata] a {} - {}\n{}", to, subject, text);
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();   // email di solo testo
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);

        try {
            mailSender.send(message);
            log.info("[EMAIL] inviata a {} - {}", to, subject);   // sul server: nei log MAI la password
        } catch (MailException e) {
            // invio fallito (password sbagliata, Gmail irraggiungibile...)
            // Lancio un'eccezione: siamo dentro @Transactional di updateStatus →
            // il DB torna com'era (account resta PENDING) e l'admin può riprovare
            log.error("[EMAIL] invio fallito a {}: {}", to, e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Email could not be sent, try again later");
        }
    }
}