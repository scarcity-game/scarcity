package com.pessimisticit.scarcity.chat;

import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * {@code /api/chat/**} needs a user's JWT from auth (RS256, {@code iss} checked against auth's JWKS): {@code 401}
 * without one, {@code 403} for a service token. Stateless. Actuator is on another port and is not secured.
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final String KIND = "kind";
    private static final String USER = "user";
    private static final String SERVICE = "service";

    /** The JWKS is fetched lazily, on the first token, so starting doesn't depend on auth. */
    @Bean
    JwtDecoder jwtDecoder(@Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri,
            ChatProperties chatProperties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(chatProperties.jwtIssuer()), SecurityConfig::knownKind);
        decoder.setJwtValidator(validator);
        return decoder;
    }

    private static OAuth2TokenValidatorResult knownKind(Jwt jwt) {
        String kind = jwt.getClaimAsString(KIND);
        if (kind == null || USER.equals(kind) || SERVICE.equals(kind)) {
            return OAuth2TokenValidatorResult.success();
        }
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(OAuth2ErrorCodes.INVALID_TOKEN, "unknown token kind", null));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/chat/**").access((authentication, context) -> user(authentication))
                        .anyRequest().permitAll())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()));
        return http.build();
    }

    /** Granted to a user's token, which has a {@code sub} and a {@code username}. */
    private static AuthorizationResult user(Supplier<? extends Authentication> authentication) {
        boolean user = authentication.get().getPrincipal() instanceof Jwt jwt
                && !SERVICE.equals(jwt.getClaimAsString(KIND))
                && jwt.getSubject() != null && jwt.getClaimAsString("username") != null;
        return new AuthorizationDecision(user);
    }
}
