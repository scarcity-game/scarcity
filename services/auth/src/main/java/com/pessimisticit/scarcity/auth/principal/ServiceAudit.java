package com.pessimisticit.scarcity.auth.principal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Audit lines for service-token exchanges, on the same logger and in the same shape as the
 * account events ({@code user.AuditLog}). Never the key, not even hashed; a failure is one
 * line whatever the cause (missing or unknown key).
 */
@Component
class ServiceAudit {

    private final Logger log;

    ServiceAudit() {
        this.log = LoggerFactory.getLogger("com.pessimisticit.scarcity.auth.audit");
    }

    void issued(String principal) {
        log.atInfo()
                .addKeyValue("event.action", "service_token")
                .addKeyValue("event.outcome", "success")
                .addKeyValue("service.principal", principal)
                .log("service-token issued for principal {}", principal);
    }

    void refused() {
        log.atInfo()
                .addKeyValue("event.action", "service_token")
                .addKeyValue("event.outcome", "failure")
                .addKeyValue("event.reason", "invalid_key")
                .log("service-token refused: invalid_key");
    }
}
