package security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

public final class JwtToken {
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ISSUER = "pharmacy-auth";

    private JwtToken() {
    }

    public static String issue(ObjectNode claims, String secret, long lifetimeSeconds) {
        requireSecret(secret);
        ObjectNode payload = claims.deepCopy();
        long now = Instant.now().getEpochSecond();
        payload.put("iss", ISSUER);
        payload.put("iat", now);
        payload.put("exp", now + lifetimeSeconds);
        try {
            String header = encode(MAPPER.writeValueAsBytes(MAPPER.createObjectNode()
                    .put("alg", "HS256").put("typ", "JWT")));
            String content = header + "." + encode(MAPPER.writeValueAsBytes(payload));
            return content + "." + encode(sign(content, secret));
        } catch (Exception e) {
            throw new IllegalStateException("Unable to issue access token", e);
        }
    }

    public static ObjectNode verify(String token, String secret) {
        requireSecret(secret);
        if (token == null) throw new IllegalArgumentException("Missing bearer token");
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) throw new IllegalArgumentException("Malformed bearer token");
        try {
            JsonNode header = MAPPER.readTree(Base64.getUrlDecoder().decode(parts[0]));
            if (!"HS256".equals(header.path("alg").asText())) {
                throw new IllegalArgumentException("Unsupported token algorithm");
            }
            byte[] expected = sign(parts[0] + "." + parts[1], secret);
            byte[] actual = Base64.getUrlDecoder().decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                throw new IllegalArgumentException("Invalid bearer token signature");
            }
            JsonNode payload = MAPPER.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if (!(payload instanceof ObjectNode)) throw new IllegalArgumentException("Invalid token claims");
            if (!ISSUER.equals(payload.path("iss").asText())) {
                throw new IllegalArgumentException("Invalid token issuer");
            }
            long expiresAt = payload.path("exp").asLong(0);
            if (expiresAt <= Instant.now().getEpochSecond()) {
                throw new IllegalArgumentException("Bearer token has expired");
            }
            if (!payload.path("userId").canConvertToInt()
                    || payload.path("userId").asInt() <= 0
                    || payload.path("role").asText().isBlank()) {
                throw new IllegalArgumentException("Required token claims are missing");
            }
            return (ObjectNode) payload;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Malformed bearer token", e);
        }
    }

    private static byte[] sign(String content, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return mac.doFinal(content.getBytes(StandardCharsets.US_ASCII));
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static void requireSecret(String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 characters");
        }
    }
}
