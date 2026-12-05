package security;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

public class JwtTokenTest {
    private static final String SECRET = "a-test-secret-longer-than-thirty-two-characters";

    @Test
    public void verifiesSignedTokenClaims() {
        ObjectNode claims = new ObjectMapper().createObjectNode();
        claims.put("userId", 42);
        claims.put("role", "AD");

        ObjectNode verified = JwtToken.verify(JwtToken.issue(claims, SECRET, 60), SECRET);

        assertEquals(42, verified.path("userId").asInt());
        assertEquals("AD", verified.path("role").asText());
    }

    @Test
    public void rejectsTamperedSignature() {
        ObjectNode claims = new ObjectMapper().createObjectNode();
        claims.put("userId", 42);
        claims.put("role", "AD");
        String token = JwtToken.issue(claims, SECRET, 60);
        String tampered = token.substring(0, token.length() - 1)
                + (token.endsWith("a") ? "b" : "a");

        assertRejected(tampered);
    }

    @Test
    public void rejectsExpiredToken() {
        ObjectNode claims = new ObjectMapper().createObjectNode();
        claims.put("userId", 42);
        claims.put("role", "AD");

        assertRejected(JwtToken.issue(claims, SECRET, -1));
    }

    private void assertRejected(String token) {
        try {
            JwtToken.verify(token, SECRET);
            fail("Expected the token to be rejected");
        } catch (IllegalArgumentException expected) {
            // Expected for invalid signatures and expired claims.
        }
    }
}
