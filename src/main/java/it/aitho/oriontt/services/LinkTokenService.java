package it.aitho.oriontt.services;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

// Codici dei link personali mandati via email (password e inviti)
@Service
public class LinkTokenService {

    private static final int TOKEN_BYTES = 32;   // 256 bit: impossibile da indovinare

    private final SecureRandom random = new SecureRandom();

    // codice nuovo, da mettere nel link (solo lettere, cifre, - e _)
    public String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // hash da salvare nel DB
    // SHA-256 e non BCrypt: dà sempre lo stesso risultato, quindi il link si ritrova con una SELECT.
    // Per una password non basterebbe, qui sì: il codice è lungo e casuale
    public String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);   // ogni Java ce l'ha
        }
    }
}
