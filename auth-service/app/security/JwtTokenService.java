package security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.typesafe.config.Config;

import javax.inject.Inject;
import javax.inject.Singleton;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * JWT implementation của TokenService
 */
@Singleton
public class JwtTokenService implements TokenService {
    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final int accessTokenMinutes;
    private final Clock clock;
    private final String issuer;
    private final String audience;

    @Inject
    public JwtTokenService(Config config, Clock clock) {
        String secret = required(config, "jwt.secret");
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("JWT_SECRET must be at least 32 bytes");
        }
        this.issuer = required(config, "jwt.issuer");
        this.audience = required(config, "jwt.audience");
        this.algorithm = Algorithm.HMAC256(secret);
        this.verifier = ((JWTVerifier.BaseVerification) JWT.require(algorithm)
                .withIssuer(issuer)
                .withAudience(audience))
                .build(clock);
        this.accessTokenMinutes = config.getInt("jwt.accessTokenMinutes");
        this.clock = clock;
    }

    @Override
    public String createAccessToken(Integer userId, String roleCode, List<Integer> branchIds, Integer currentBranchId) {
        validateIdentityClaims(userId, roleCode, branchIds, currentBranchId);
        Instant now = clock.instant();
        Instant expiry = now.plus(accessTokenMinutes, ChronoUnit.MINUTES);
        
        var builder = JWT.create()
            .withSubject(userId.toString())
            .withClaim("userId", userId)
            .withClaim("role", roleCode)
            .withClaim("branch_ids", branchIds)
            .withClaim("jti", UUID.randomUUID().toString())
            .withIssuer(issuer)
            .withAudience(audience)
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(expiry));
        
        if (currentBranchId != null) {
            builder.withClaim("current_branch_id", currentBranchId);
        }
        
        return builder.sign(algorithm);
    }

    @Override
    public TokenPayload verifyToken(String token) {
        try {
            DecodedJWT jwt = verifier.verify(token);
            
            Integer userId = Integer.parseInt(jwt.getSubject());
            Integer claimedUserId = jwt.getClaim("userId").asInt();
            String roleCode = jwt.getClaim("role").asString();
            
            // Đọc branch_ids từ claim
            List<Integer> branchIds = jwt.getClaim("branch_ids").asList(Integer.class);
            
            Integer currentBranchId = null;
            if (!jwt.getClaim("current_branch_id").isNull()) {
                currentBranchId = jwt.getClaim("current_branch_id").asInt();
            }
            
            String jti = jwt.getClaim("jti").asString();
            validateIdentityClaims(userId, roleCode, branchIds, currentBranchId);
            if (claimedUserId == null || !claimedUserId.equals(userId)) {
                throw new IllegalArgumentException("JWT sub and userId claims do not match");
            }
            
            return new TokenPayload(userId, roleCode, branchIds, currentBranchId, jti);
            
        } catch (JWTVerificationException e) {
            throw new TokenInvalidException("Invalid or expired token", e);
        } catch (Exception e) {
            throw new TokenInvalidException("Failed to parse token", e);
        }
    }

    private void validateIdentityClaims(
            Integer userId,
            String roleCode,
            List<Integer> branchIds,
            Integer currentBranchId) {
        if (userId == null || userId < 1
                || roleCode == null || !Set.of("AD", "WH", "SP").contains(roleCode)
                || branchIds == null
                || branchIds.stream().anyMatch(branchId -> branchId == null || branchId < 1)
                || new HashSet<>(branchIds).size() != branchIds.size()
                || (currentBranchId != null && !branchIds.contains(currentBranchId))) {
            throw new IllegalArgumentException("Invalid JWT identity claims");
        }
    }

    private static String required(Config config, String path) {
        if (!config.hasPath(path) || config.getString(path).isBlank()) {
            throw new IllegalArgumentException("Required JWT configuration is missing: " + path);
        }
        return config.getString(path);
    }
}
