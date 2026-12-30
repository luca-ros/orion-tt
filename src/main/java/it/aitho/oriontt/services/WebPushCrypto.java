package it.aitho.oriontt.services;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;

// La parte "matematica" delle notifiche push, solo con le classi di Java (nessuna libreria esterna).
// Fa due cose, scritte in due standard:
// 1. encrypt: cifra il testo, così Google e Apple lo consegnano senza poterlo leggere (RFC 8291)
// 2. createJwt: firma la richiesta con la nostra chiave privata, per dire "sono Orion TT" (RFC 8292, VAPID)
public final class WebPushCrypto {

    private static final int PUBLIC_KEY_BYTES = 65;   // 0x04 + 32 byte di x + 32 byte di y
    private static final int AUTH_BYTES = 16;
    private static final ECParameterSpec P256 = p256();

    private WebPushCrypto() {   // solo metodi static: non si crea un oggetto
    }

    // le chiavi viaggiano come testo in base64url (base64 senza i caratteri + / =)
    public static byte[] decode(String base64Url) {
        return Base64.getUrlDecoder().decode(base64Url);
    }

    public static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // le due chiavi mandate dal telefono hanno la forma giusta?
    public static boolean areValidKeys(String p256dh, String auth) {
        try {
            toPublicKey(decode(p256dh));
            return decode(auth).length == AUTH_BYTES;
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            return false;
        }
    }

    // ===== 1. cifratura =====

    // p256dh e auth: le chiavi del telefono. Solo quel telefono può decifrare il risultato
    public static byte[] encrypt(String text, String p256dh, String auth) throws GeneralSecurityException {
        byte[] phonePublic = decode(p256dh);
        byte[] authSecret = decode(auth);

        // coppia di chiavi e "sale" nuovi per ogni messaggio
        KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(P256);
        KeyPair ours = generator.generateKeyPair();
        byte[] ourPublic = toBytes((ECPublicKey) ours.getPublic());
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);

        // segreto comune: noi e il telefono arriviamo allo stesso valore senza spedircelo
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(ours.getPrivate());
        agreement.doPhase(toPublicKey(phonePublic), true);
        byte[] shared = agreement.generateSecret();

        // dal segreto si ricavano la chiave (16 byte) e il nonce (12 byte) per AES
        byte[] info = concat(ascii("WebPush: info\0"), phonePublic, ourPublic, new byte[]{1});
        byte[] inputKey = hmac(hmac(authSecret, shared), info);
        byte[] prk = hmac(salt, inputKey);
        byte[] key = Arrays.copyOf(hmac(prk, ascii("Content-Encoding: aes128gcm\0\1")), 16);
        byte[] nonce = Arrays.copyOf(hmac(prk, ascii("Content-Encoding: nonce\0\1")), 12);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
        // il byte 2 in fondo vuol dire "questo è l'ultimo pezzo"
        byte[] encrypted = cipher.doFinal(concat(text.getBytes(StandardCharsets.UTF_8), new byte[]{2}));

        // intestazione: sale, dimensione dei pezzi (4096), lunghezza della chiave, la nostra chiave pubblica
        byte[] recordSize = ByteBuffer.allocate(4).putInt(4096).array();
        return concat(salt, recordSize, new byte[]{(byte) ourPublic.length}, ourPublic, encrypted);
    }

    // ===== 2. firma =====

    // audience: l'indirizzo di Google o Apple a cui scriviamo · expiresAt: scadenza in secondi (massimo 24 ore)
    public static String createJwt(String audience, String subject, long expiresAt, String privateKey)
            throws GeneralSecurityException {
        String header = "{\"typ\":\"JWT\",\"alg\":\"ES256\"}";
        String claims = "{\"aud\":\"" + audience + "\",\"exp\":" + expiresAt + ",\"sub\":\"" + subject + "\"}";
        String content = encode(ascii(header)) + "." + encode(ascii(claims));

        PrivateKey key = KeyFactory.getInstance("EC")
                .generatePrivate(new ECPrivateKeySpec(new BigInteger(1, decode(privateKey)), P256));
        // P1363Format: la firma nel formato che vuole un JWT (64 byte)
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initSign(key);
        signature.update(ascii(content));
        return content + "." + encode(signature.sign());
    }

    // ===== metodi di supporto =====

    static PublicKey toPublicKey(byte[] bytes) throws GeneralSecurityException {
        if (bytes.length != PUBLIC_KEY_BYTES || bytes[0] != 4) {
            throw new InvalidKeyException("Not an uncompressed P-256 key");
        }
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(bytes, 1, 33));
        BigInteger y = new BigInteger(1, Arrays.copyOfRange(bytes, 33, 65));
        // il punto deve stare sulla curva: y² = x³ + ax + b (mod p)
        BigInteger p = ((ECFieldFp) P256.getCurve().getField()).getP();
        BigInteger right = x.pow(3).add(P256.getCurve().getA().multiply(x)).add(P256.getCurve().getB()).mod(p);
        if (x.compareTo(p) >= 0 || y.compareTo(p) >= 0 || !y.pow(2).mod(p).equals(right)) {
            throw new InvalidKeyException("Point is not on the curve");
        }
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(x, y), P256));
    }

    static byte[] toBytes(ECPublicKey key) {
        byte[] result = new byte[PUBLIC_KEY_BYTES];
        result[0] = 4;
        copyRight(key.getW().getAffineX(), result, 33);
        copyRight(key.getW().getAffineY(), result, 65);
        return result;
    }

    // scrive il numero in modo che finisca alla posizione "end" (gli zeri davanti restano)
    private static void copyRight(BigInteger number, byte[] target, int end) {
        byte[] bytes = number.toByteArray();
        int length = Math.min(bytes.length, 32);   // toByteArray può aggiungere uno 0 davanti
        System.arraycopy(bytes, bytes.length - length, target, end - length, length);
    }

    private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data);
    }

    private static byte[] ascii(String text) {
        return text.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private static ECParameterSpec p256() {
        try {
            AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            return parameters.getParameterSpec(ECParameterSpec.class);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("P-256 not available", e);
        }
    }
}
