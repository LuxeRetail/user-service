package com.luxeretail.user.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/users/auth/dev-token").permitAll()
                        .requestMatchers("/api/users/**").authenticated()
                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                )
                .build();
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(this::extractAuthorities);
        return converter;
    }

    @Bean
    @ConditionalOnProperty(name = "app.security.mode", havingValue = "cognito", matchIfMissing = true)
    public JwtDecoder cognitoJwtDecoder(
            @Value("${app.security.cognito.issuer-uri}") String issuerUri,
            @Value("${app.security.cognito.client-id:}") String expectedClientId
    ) {
        NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuerUri);
        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuerUri);
        OAuth2TokenValidator<Jwt> cognitoValidator = cognitoTokenValidator(expectedClientId);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, cognitoValidator));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> cognitoTokenValidator(String expectedClientId) {
        return jwt -> {
            String tokenUse = jwt.getClaimAsString("token_use");
            if (!"access".equals(tokenUse) && !"id".equals(tokenUse)) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Cognito token_use must be 'access' or 'id'", null)
                );
            }
            if (expectedClientId != null && !expectedClientId.isBlank()) {
                String clientId = jwt.getClaimAsString("client_id");
                List<String> audience = jwt.getAudience();
                boolean matchesClient = expectedClientId.equals(clientId)
                        || (audience != null && audience.contains(expectedClientId));
                if (!matchesClient) {
                    return OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "Token was not issued for this Cognito App Client", null)
                    );
                }
            }
            return OAuth2TokenValidatorResult.success();
        };
    }

    @Bean
    @ConditionalOnProperty(name = "app.security.mode", havingValue = "local")
    public JwtDecoder localJwtDecoder(@Value("${app.security.local-jwt.secret}") String secret) {
        return NimbusJwtDecoder.withSecretKey(hmacSecretKey(secret))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.security.mode", havingValue = "local")
    public JwtEncoder localJwtEncoder(@Value("${app.security.local-jwt.secret}") String secret) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(hmacSecretKey(secret)));
    }

    public static CurrentUser currentUser(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        String issuer = jwt.getIssuer() != null
                ? jwt.getIssuer().toString()
                : String.valueOf(jwt.getClaimAsString("iss"));
        String subject = jwt.getSubject();
        String email = jwt.getClaimAsString("email");
        if (email == null || email.isBlank()) {
            email = jwt.getClaimAsString("username");
        }
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(auth -> auth.startsWith("ROLE_"))
                .map(auth -> auth.substring("ROLE_".length()))
                .collect(Collectors.toSet());
        return new CurrentUser(issuer, subject, issuer + "#" + subject, email, roles);
    }

    private Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        addRoleClaim(jwt, "roles", authorities);
        addRoleClaim(jwt, "cognito:groups", authorities);
        return authorities;
    }

    private void addRoleClaim(Jwt jwt, String claimName, Set<GrantedAuthority> authorities) {
        Object claim = jwt.getClaims().get(claimName);
        if (claim instanceof Collection<?> values) {
            for (Object value : values) {
                if (value != null && !value.toString().isBlank()) {
                    String role = value.toString().trim().toUpperCase();
                    if (!role.startsWith("ROLE_")) {
                        role = "ROLE_" + role;
                    }
                    authorities.add(new SimpleGrantedAuthority(role));
                }
            }
        }
    }

    private SecretKey hmacSecretKey(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public record CurrentUser(
            String issuer,
            String subject,
            String principalKey,
            String email,
            Set<String> roles
    ) {
    }
}
