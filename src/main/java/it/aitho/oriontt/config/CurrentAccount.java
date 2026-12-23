package it.aitho.oriontt.config;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

// Chi sta facendo la richiesta: letto dal token che Spring Security ha già verificato
// Serve ai Service che filtrano i dati per club, senza passare il token in ogni metodo
@Component
public class CurrentAccount {

    // id dell'account loggato
    public Long id() {
        return Long.valueOf(jwt().getSubject());
    }

    // admin dell'APP (non di un club): vede tutto, serve per decidere le contestazioni
    public boolean isAppAdmin() {
        return "ADMIN".equals(jwt().getClaimAsString("role"));
    }

    private Jwt jwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required");
    }
}
