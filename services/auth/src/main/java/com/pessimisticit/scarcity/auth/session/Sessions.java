package com.pessimisticit.scarcity.auth.session;

import com.pessimisticit.scarcity.auth.AuthProperties;
import com.pessimisticit.scarcity.auth.session.RefreshTokenRepository.Issued;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Users' login sessions (services/auth/AGENTS.md, "Sessions"): begun, renewed and ended by refresh tokens. */
@Service
public class Sessions {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthProperties.Session limits;
    private final Clock clock;

    Sessions(RefreshTokenRepository refreshTokenRepository, AuthProperties authProperties, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.limits = authProperties.session();
        this.clock = clock;
    }

    /** The first refresh token of a new session of {@code userId}. */
    @Transactional
    public RefreshToken begin(UUID userId) {
        Instant now = clock.instant();
        refreshTokenRepository.deleteIssuedBefore(userId, now.minus(limits.idle()));
        return issue(new Issued(userId, UUID.randomUUID(), now, now, null));
    }

    /**
     * The next refresh token of {@code userId}'s session, for {@code token}; empty if that renews nothing: it is
     * unknown, another user's or too old. One used before is a copy somebody else has, so its session ends, unless it
     * was only just used: two tabs share one, and an answer can get lost.
     */
    @Transactional
    public Optional<RefreshToken> renew(RefreshToken token, UUID userId) {
        Instant now = clock.instant();
        Optional<Issued> found = refreshTokenRepository.lock(token)
                .filter(issued -> issued.userId().equals(userId))
                .filter(issued -> issued.issuedAt().plus(limits.idle()).isAfter(now)
                        && issued.sessionStartedAt().plus(limits.longest()).isAfter(now));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Issued issued = found.get();
        if (issued.usedAt() != null && issued.usedAt().plus(limits.reuse()).isBefore(now)) {
            refreshTokenRepository.deleteSession(issued.sessionId());
            return Optional.empty();
        }
        refreshTokenRepository.markUsed(token, now);
        return Optional.of(issue(new Issued(userId, issued.sessionId(), issued.sessionStartedAt(), now, null)));
    }

    /** Ends the session of {@code token}, if it is of one. */
    @Transactional
    public void end(RefreshToken token) {
        refreshTokenRepository.lock(token).ifPresent(issued ->
                refreshTokenRepository.deleteSession(issued.sessionId()));
    }

    private RefreshToken issue(Issued issued) {
        RefreshToken next = RefreshToken.generate();
        refreshTokenRepository.insert(next, issued);
        return next;
    }
}
