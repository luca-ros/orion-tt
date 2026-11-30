package it.aitho.oriontt.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// @Configuration: Spring legge questa class all'avvio per configurare l'app
// WebMvcConfigurer: interface di Spring per personalizzare la parte web (qui: il CORS)
@Configuration
public class WebConfig implements WebMvcConfigurer {

    // @Value legge app.cors.allowed-origins da application.properties
    // String[]: se ci sono più indirizzi separati da virgola, Spring li divide da solo
    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    // CORS per TUTTI gli endpoint che iniziano con /api/ → vale per tutti i Controller
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)                                   // chi può chiamare
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"); // con quali metodi HTTP
    }
}