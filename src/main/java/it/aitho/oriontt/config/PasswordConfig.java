package it.aitho.oriontt.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    // @Bean: Spring crea UN PasswordEncoder e lo passa a chi lo chiede nel costruttore (DI)
    // lo useremo qui per l'approvazione e domani per il login (stesso encoder = stesso hash)
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}