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

    public static final String SCOPE_CUSTOMERS_READ = "SCOPE_luxeretail-users/customers.read";
    public static final String SCOPE_EMPLOYEES_READ = "SCOPE_luxeretail-users/employees.read";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/users/auth/dev-token").permitAll()
                        .requestMatchers("/api/users/me", "/api/users/me/customer").hasAuthority("ROLE_USER")
                        .requestMatchers(HttpMethod.POST, "/api/users/customers").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers(HttpMethod.POST, "/api/users/customers/*/addresses").hasAuthority("ROLE_USER")
                        .requestMatchers(HttpMethod.PATCH, "/api/users/customers/**").hasAuthority("ROLE_USER")
                        .requestMatchers(HttpMethod.PUT, "/api/users/customers/**").hasAuthority("ROLE_USER")
                        .requestMatchers(HttpMethod.DELETE, "/api/users/customers/**").hasAuthority("ROLE_USER")
                        .requestMatchers(HttpMethod.GET, "/api/users/customers/*", "/api/users/customers/*/addresses", "/api/users/customers/*/addresses/*").hasAnyAuthority("ROLE_USER", "ROLE_ADMIN", "ROLE_STAFF", "ROLE_CUSTOMER", "ROLE_SERVICE", SCOPE_CUSTOMERS_READ)
                        .requestMatchers("/api/users/customers", "/api/users/customers/**").hasAnyRole("ADMIN", "STAFF", "CUSTOMER", "SERVICE")
                        .requestMatchers(HttpMethod.GET, "/api/users/employees").hasAnyRole("ADMIN", "STAFF")
                        .requestMatchers(HttpMethod.GET, "/api/users/employees/*").hasAnyAuthority("ROLE_ADMIN", "ROLE_STAFF", "ROLE_CUSTOMER", "ROLE_SERVICE", SCOPE_EMPLOYEES_READ)
                        .requestMatchers("/api/users/**").hasAnyRole("ADMIN", "STAFF", "CUSTOMER")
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
            @Value("${app.security.cognito.client-id:}") String userClientId,
            @Value("${app.security.cognito.m2m-client-id:}") String m2mClientId
    ) {
        NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuerUri);
        OAuth2TokenValidator<Jwt> withIssuer = JwtValidators.createDefaultWithIssuer(issuerUri);
        OAuth2TokenValidator<Jwt> cognitoValidator = cognitoTokenValidator(userClientId, m2mClientId);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withIssuer, cognitoValidator));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> cognitoTokenValidator(String userClientId, String m2mClientId) {
        Set<String> allowedClients = new LinkedHashSet<>();
        addNonBlank(allowedClients, userClientId);
        addNonBlank(allowedClients, m2mClientId);

        return jwt -> {
            String tokenUse = jwt.getClaimAsString("token_use");
            if (!"access".equals(tokenUse) && !"id".equals(tokenUse)) {
                return OAuth2TokenValidatorResult.failure(
                        new OAuth2Error("invalid_token", "Cognito token_use must be 'access' or 'id'", null)
                );
            }
            if (!allowedClients.isEmpty()) {
                String clientId = jwt.getClaimAsString("client_id");
                List<String> audience = jwt.getAudience();
                boolean matchesClient = (clientId != null && allowedClients.contains(clientId))
                        || (audience != null && audience.stream().anyMatch(allowedClients::contains));
                if (!matchesClient) {
                    return OAuth2TokenValidatorResult.failure(
                            new OAuth2Error("invalid_token", "Token was not issued for an allowed Cognito App Client", null)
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
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(auth -> auth.startsWith("ROLE_") && !"ROLE_USER".equals(auth))
                .map(auth -> auth.substring("ROLE_".length()))
                .collect(Collectors.toSet());
        return new CurrentUser(issuer, subject, issuer + "#" + subject, email, roles);
    }

    private Collection<GrantedAuthority> extractAuthorities(Jwt jwt) {
        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        addRoleClaim(jwt, "roles", authorities);
        addRoleClaim(jwt, "cognito:groups", authorities);
        addScopeClaims(jwt, authorities);

        if (!isMachineToMachineToken(jwt) && !authorities.contains(new SimpleGrantedAuthority("ROLE_SERVICE"))) {
            authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        }
        return authorities;
    }

    private boolean isMachineToMachineToken(Jwt jwt) {
        boolean hasUserIdentity = jwt.hasClaim("username")
                || jwt.hasClaim("cognito:username")
                || jwt.hasClaim("email")
                || jwt.hasClaim("cognito:groups")
                || jwt.hasClaim("roles");
        return !hasUserIdentity && jwt.hasClaim("scope");
    }

    private void addScopeClaims(Jwt jwt, Set<GrantedAuthority> authorities) {
        String scope = jwt.getClaimAsString("scope");
        if (scope != null && !scope.isBlank()) {
            for (String token : scope.trim().split("\\s+")) {
                if (!token.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority("SCOPE_" + token));
                }
            }
        }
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

    private static void addNonBlank(Set<String> target, String value) {
        if (value != null && !value.isBlank()) {
            for (String item : value.split(",")) {
                if (!item.isBlank()) {
                    target.add(item.trim());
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
