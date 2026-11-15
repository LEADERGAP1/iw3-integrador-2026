package ar.edu.iua.iw3.security;

import org.junit.jupiter.api.Test;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class JwtConfigurationTest {
    @Test
    void rechazaExpiracionesNoPositivas() {
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties("", 0));
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties("", -1));
    }

    @Test
    void rechazaSecretosAusentesInvalidosOCortos() {
        var config = new SecurityConfiguration();
        for (String secret : new String[] {null, "", "no-es-base64!", "Y29ydGE="}) {
            assertThrows(IllegalStateException.class, () -> config.jwtKey(new JwtProperties(secret, 3600)));
        }
    }

    @Test
    void aceptaUnaClaveDe256Bits() {
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        var actual = new SecurityConfiguration().jwtKey(new JwtProperties(
                Base64.getEncoder().encodeToString(key), 3600));
        assertEquals("HmacSHA256", actual.getAlgorithm());
        assertArrayEquals(key, actual.getEncoded());
    }
}
