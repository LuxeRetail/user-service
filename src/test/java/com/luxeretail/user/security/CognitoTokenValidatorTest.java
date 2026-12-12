package com.luxeretail.user.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

class CognitoTokenValidatorTest {

    private static final String USER_CLIENT_ID = "msfgcttasq0bfook4ii9d95sg";
    private static final String M2M_CLIENT_ID = "m2m-notification-client";
    private final OAuth2TokenValidator<Jwt> validator =
            SecurityConfig.cognitoTokenValidator(USER_CLIENT_ID, M2M_CLIENT_ID);

    @Test
    void acceptsValidCognitoAccessToken() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("sub-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("token_use", "access")
                .claim("client_id", USER_CLIENT_ID)
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isFalse();
    }

    @Test
    void acceptsValidCognitoIdToken() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("sub-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("token_use", "id")
                .audience(List.of(USER_CLIENT_ID))
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isFalse();
    }

    @Test
    void acceptsValidCognitoM2mAccessToken() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(M2M_CLIENT_ID)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("token_use", "access")
                .claim("client_id", M2M_CLIENT_ID)
                .claim("scope", "luxeretail-users/customers.read")
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isFalse();
    }

    @Test
    void rejectsWrongAppClientOrTokenUse() {
        Jwt wrongClient = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("sub-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("token_use", "access")
                .claim("client_id", "other-client-id")
                .build();

        Jwt wrongUse = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("sub-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("token_use", "refresh")
                .claim("client_id", USER_CLIENT_ID)
                .build();

        assertThat(validator.validate(wrongClient).hasErrors()).isTrue();
        assertThat(validator.validate(wrongUse).hasErrors()).isTrue();
    }
}
