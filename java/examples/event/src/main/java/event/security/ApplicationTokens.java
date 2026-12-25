package event.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * The secret of the link to an application: its id, its event and when the link ends, encrypted and authenticated
 * (AES-256-GCM). It is stored nowhere, and a changed one cannot be read.
 */
@Component
public class ApplicationTokens {
    private static final int IV = 12;
    private static final int TAG_BITS = 128;
    private final SecureRandom random = new SecureRandom();
    private final SecretKeySpec key;

    /** What a token says. */
    public record Claim(String applicationId, String eventId, Instant expiresAt) {
    }

    ApplicationTokens(@Value("${event.token-key}") String key, Environment environment) {
        this.key = new SecretKeySpec(key.isBlank() ? temporary(environment) : Base64.getDecoder().decode(key), "AES");
        if (this.key.getEncoded().length != 32) {
            throw new IllegalStateException("event.token-key is not 32 bytes in Base64");
        }
    }

    public String issue(String applicationId, String eventId, Instant expiresAt) {
        var iv = new byte[IV];
        random.nextBytes(iv);
        var plain = String.join("|", applicationId, eventId, String.valueOf(expiresAt.getEpochSecond())).getBytes(StandardCharsets.UTF_8);
        try {
            var sealed = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain);

            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(ByteBuffer.allocate(IV + sealed.length).put(iv).put(sealed).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nothing for a token this application did not issue. Whether it has expired, the caller asks. */
    public Optional<Claim> read(String token) {
        try {
            var bytes = Base64.getUrlDecoder().decode(token);
            if (bytes.length <= IV) {
                return Optional.empty();
            }

            var plain = cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(bytes, IV)).doFinal(bytes, IV, bytes.length - IV);
            var parts = new String(plain, StandardCharsets.UTF_8).split("\\|");

            return Optional.of(new Claim(parts[0], parts[1], Instant.ofEpochSecond(Long.parseLong(parts[2]))));
        } catch (IllegalArgumentException | GeneralSecurityException e) {
            return Optional.empty();
        }
    }

    private Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        var cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));

        return cipher;
    }

    /** Only for development: links made with it end with the process. */
    private byte[] temporary(Environment environment) {
        if (!environment.acceptsProfiles(Profiles.of("fake | dev-login"))) {
            throw new IllegalStateException("Set EVENT_TOKEN_KEY to 32 bytes in Base64: openssl rand -base64 32");
        }

        LoggerFactory.getLogger(ApplicationTokens.class).warn("No EVENT_TOKEN_KEY: the links of the applications end with this process.");
        var bytes = new byte[32];
        random.nextBytes(bytes);

        return bytes;
    }
}
