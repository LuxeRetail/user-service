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
 * Local-dev helper for minting HS256 JWTs before Amazon Cognito is configured.
 * Disabled automatically when app.security.mode=cognito (prod profile).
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
        String email = (request != null && request.email() != null && !request.email().isBlank())
                ? request.email().trim()
                : subject + "@luxeretail.local";
        List<String> roles = (request != null && request.roles() != null && !request.roles().isEmpty())
                ? request.roles().stream().map(r -> r.trim().toUpperCase()).toList()
                : List.of("CUSTOMER");

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .claim("email", email)
                .claim("roles", roles)
                .build();

        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)
        ).getTokenValue();

        return new DevTokenResponse(token, "Bearer", ttlSeconds, issuer, subject, issuer + "#" + subject, roles);
    }

    public record DevTokenRequest(String subject, String email, List<String> roles) {
    }

    public record DevTokenResponse(
            String accessToken,
            String tokenType,
            long expiresIn,
            String issuer,
            String subject,
            String principalKey,
            List<String> roles
    ) {
    }
}
