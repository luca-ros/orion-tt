package it.aitho.oriontt.services;

import org.junit.jupiter.api.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;

import static org.junit.jupiter.api.Assertions.*;

class WebPushCryptoTest {

    // chiavi finte ma valide, come quelle che manda un telefono
    private static KeyPair newKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    static String validP256dh() throws Exception {
        return WebPushCrypto.encode(WebPushCrypto.toBytes((ECPublicKey) newKeys().getPublic()));
    }

    static String validAuth() {
        return WebPushCrypto.encode(new byte[16]);
    }

    // Caso: chiavi giuste → true
    @Test
    void areValidKeys_realKeys_returnsTrue() throws Exception {
        assertTrue(WebPushCrypto.areValidKeys(validP256dh(), validAuth()));
    }

    // Caso: testo a caso, punto fuori dalla curva, auth troppo corta → false, senza exception
    @Test
    void areValidKeys_wrongKeys_returnsFalse() throws Exception {
        byte[] offCurve = WebPushCrypto.decode(validP256dh());
        offCurve[64] ^= 1;   // cambio un bit: il punto non sta più sulla curva

        assertFalse(WebPushCrypto.areValidKeys("ciao!!", validAuth()));
        assertFalse(WebPushCrypto.areValidKeys(WebPushCrypto.encode(offCurve), validAuth()));
        assertFalse(WebPushCrypto.areValidKeys(validP256dh(), "abcd"));
    }

    // Caso: lo stesso testo cifrato due volte dà risultati diversi (sale e chiavi nuovi ogni volta)
    @Test
    void encrypt_sameTextTwice_givesDifferentResults() throws Exception {
        String p256dh = validP256dh();

        byte[] first = WebPushCrypto.encrypt("ciao", p256dh, validAuth());
        byte[] second = WebPushCrypto.encrypt("ciao", p256dh, validAuth());

        // 86 byte di intestazione + 4 del testo + 1 di fine + 16 di controllo
        assertEquals(107, first.length);
        assertFalse(java.util.Arrays.equals(first, second));
    }

    // Caso: la firma del JWT si verifica con la chiave pubblica
    @Test
    void createJwt_signatureIsValid() throws Exception {
        KeyPair keys = newKeys();
        String privateKey = WebPushCrypto.encode(((ECPrivateKey) keys.getPrivate()).getS().toByteArray());

        String jwt = WebPushCrypto.createJwt("https://fcm.googleapis.com", "https://oriontt.app", 1800000000L, privateKey);

        String[] parts = jwt.split("\\.");
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initVerify(keys.getPublic());
        signature.update((parts[0] + "." + parts[1]).getBytes());
        assertTrue(signature.verify(WebPushCrypto.decode(parts[2])));
    }
}
