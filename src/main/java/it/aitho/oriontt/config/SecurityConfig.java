package it.aitho.oriontt.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

// Qui decidiamo CHI può chiamare COSA, e come si creano/verificano i token JWT
@Configuration
public class SecurityConfig {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CSRF serve con i cookie di sessione; noi usiamo il token nell'header → disattivato
                .csrf(csrf -> csrf.disable())
                // usa la configurazione CORS che abbiamo già in WebConfig
                .cors(Customizer.withDefaults())
                // STATELESS: il server non ricorda nessuno, ogni richiesta porta il suo token
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // le regole si leggono dall'alto: vale la prima che corrisponde
                .authorizeHttpRequests(auth -> auth
                        // richieste "preflight" del browser (CORS): sempre permesse
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // pubblici: login, iscrizione, link per la password
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/accounts/register",
                                "/api/auth/password-link", "/api/auth/password").permitAll()
                        // pubblici: chi apre un invito può non avere ancora un account (lo protegge il codice del link)
                        .requestMatchers(HttpMethod.GET, "/api/invitations/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/invitations/*/register").permitAll()
                        // pagina di errore di Spring: permessa, così vedi il vero 400/404 e non un 401
                        .requestMatchers("/error").permitAll()
                        // solo ADMIN: lista account e approvazione
                        .requestMatchers(HttpMethod.GET, "/api/accounts").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/accounts/*/status").hasRole("ADMIN")
                        // solo ADMIN: contestate di tutti i club
                        .requestMatchers(HttpMethod.GET, "/api/matches/disputed").hasRole("ADMIN")
                        // solo ADMIN: cambio email di un giocatore
                        // (senza questa riga chiunque sia loggato cambia l'email degli altri)
                        .requestMatchers(HttpMethod.PATCH, "/api/players/*").hasRole("ADMIN")
                        // tutto il resto: basta essere loggati
                        .anyRequest().authenticated()
                )
                // "resource server" = ogni richiesta deve avere un JWT valido nell'header Authorization
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));

        return http.build();
    }

    // chiave segreta (HMAC SHA-256) costruita dal testo di app.jwt.secret
    private SecretKey secretKey() {
        return new SecretKeySpec(jwtSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    // crea (firma) i token → usato da AuthService al login
    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey()));
    }

    // verifica i token → usato da Spring Security a ogni richiesta
    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(secretKey()).macAlgorithm(MacAlgorithm.HS256).build();
    }

    // legge il claim "role" del token (es. "ADMIN") e lo trasforma in ROLE_ADMIN per hasRole("ADMIN")
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}