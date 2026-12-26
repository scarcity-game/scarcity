package com.pessimisticit.scarcity.auth.principal;

import com.pessimisticit.scarcity.auth.AuthProperties;
import com.pessimisticit.scarcity.auth.jwt.TokenService;
import com.pessimisticit.scarcity.auth.jwt.TokenService.IssuedToken;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code POST /api/auth/service-token}: a service principal exchanges its API key
 * ({@code X-Api-Key}) for a short-lived JWT it uses on REST and on the subscriptions
 * WebSocket (root AGENTS.md, "Auth"). A missing and an unknown key get the same 401.
 */
@RestController
@RequestMapping("/api/auth")
public class ServiceTokenController {

    static final String HEADER = "X-Api-Key";

    private final ServiceKeys serviceKeys;
    private final TokenService tokenService;
    private final Duration ttl;
    private final ServiceAudit serviceAudit;

    public ServiceTokenController(ServiceKeys serviceKeys, TokenService tokenService, AuthProperties authProperties,
            ServiceAudit serviceAudit) {
        this.serviceKeys = serviceKeys;
        this.tokenService = tokenService;
        this.ttl = authProperties.serviceToken().ttl();
        this.serviceAudit = serviceAudit;
    }

    @PostMapping("/service-token")
    public ResponseEntity<?> exchange(@RequestHeader(name = HEADER, required = false) String key) {
        Optional<String> principal = key == null ? Optional.empty() : serviceKeys.principalFor(key);
        if (principal.isEmpty()) {
            serviceAudit.refused();
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.WWW_AUTHENTICATE, "ApiKey")
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid service key"));
        }
        IssuedToken token = tokenService.mintService(principal.get(), ttl);
        serviceAudit.issued(principal.get());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new ServiceTokenResponse(token.token(), ttl.toSeconds()));
    }

    /** {@code expiresIn} is the token's lifetime in seconds, as in RFC 6749's token response. */
    public record ServiceTokenResponse(String token, long expiresIn) {
    }
}
