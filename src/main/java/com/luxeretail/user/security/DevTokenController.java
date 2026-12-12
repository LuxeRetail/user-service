package com.luxeretail.user.security;

import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Local-dev helper for minting HS256 user or M2M JWTs before AWS Cognito is used.
 * Disabled automatically when app.security.mode=cognito.
 */
@RestController
@RequestMapping("/api/users/auth")
@ConditionalOnProperty(name = "app.security.mode", havingValue = "local")
public class DevTokenController {

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final long ttlSeconds;

    public DevTokenController(
            JwtEncoder jwtEncoder,
            @Value("${app.security.local-jwt.issuer}") String issuer,
            @Value("${app.security.local-jwt.ttl-seconds:3600}") long ttlSeconds
    ) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = issuer;
        this.ttlSeconds = ttlSeconds;
    }

    @PostMapping("/dev-token")
    public DevTokenResponse issueDevToken(@RequestBody(required = false) DevTokenRequest request) {
        String subject = (request != null && request.subject() != null && !request.subject().isBlank())
                ? request.subject().trim()
                : "dev-user-1";
        List<String> scopes = (request != null && request.scopes() != null)
                ? request.scopes().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList()
                : List.of();
        boolean isM2m = !scopes.isEmpty() && (request.roles() == null || request.roles().isEmpty());

        Instant now = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds));

        List<String> roles = List.of();
        if (isM2m) {
            claims.claim("scope", String.join(" ", scopes));
        } else {
            String email = (request != null && request.email() != null && !request.email().isBlank())
                    ? request.email().trim()
                    : subject + "@luxeretail.local";
            roles = (request != null && request.roles() != null && !request.roles().isEmpty())
                    ? request.roles().stream().map(r -> r.trim().toUpperCase()).toList()
                    : List.of("CUSTOMER");
            claims.claim("email", email);
            claims.claim("roles", roles);
            if (!scopes.isEmpty()) {
                claims.claim("scope", String.join(" ", scopes));
            }
        }

        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())
        ).getTokenValue();

        return new DevTokenResponse(token, "Bearer", ttlSeconds, issuer, subject, issuer + "#" + subject, roles, scopes);
    }

    public record DevTokenRequest(String subject, String email, List<String> roles, List<String> scopes) {
    }

    public record DevTokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            String issuer,
            String subject,
            String principalKey,
            List<String> roles,
            List<String> scopes
    ) {
    }
}
