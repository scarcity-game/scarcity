package com.pessimisticit.scarcity.auth.user;

import com.pessimisticit.scarcity.auth.AuthProperties;
import com.pessimisticit.scarcity.auth.jwt.TokenService;
import com.pessimisticit.scarcity.auth.jwt.TokenService.IssuedToken;
import com.pessimisticit.scarcity.auth.session.RefreshToken;
import com.pessimisticit.scarcity.auth.session.Sessions;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.BadCredentialsException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.InvalidRequestException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.InvalidTokenException;
import com.pessimisticit.scarcity.auth.user.AuthExceptions.UsernameTakenException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final BCryptPasswordEncoder encoder;
    private final AuditLog auditLog;
    private final Sessions sessions;
    /** Hash of a random password, compared against when the user doesn't exist (timing). */
    private final String dummyHash;

    public AuthService(UserRepository userRepository, TokenService tokenService, AuthProperties authProperties,
            AuditLog auditLog, Sessions sessions) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.encoder = new BCryptPasswordEncoder(authProperties.password().bcryptStrength());
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
        this.auditLog = auditLog;
        this.sessions = sessions;
    }

    public User register(String username, String password) {
        // Lengths are checked on the normalised form: NFKC can change the code point and byte counts.
        Password normalized = new Password(password).normalized();
        List<FieldError> errors = new ArrayList<>(new Username(username).errors());
        errors.addAll(normalized.errors());
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
        // Cheap pre-check to skip bcrypt work; the unique index is the real guard (races).
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            auditLog.registerFailedUsernameTaken();
            throw new UsernameTakenException();
        }
        String hash = encoder.encode(normalized.value());
        User created;
        try {
            created = userRepository.insert(UUID.randomUUID(), username, hash);
        } catch (DuplicateKeyException e) {
            auditLog.registerFailedUsernameTaken();
            throw new UsernameTakenException();
        }
        auditLog.registered(created.id());
        return created;
    }

    /** What a login or a renewal gives: an access token, and the refresh token that gets the next. */
    public record Tokens(IssuedToken access, RefreshToken refresh) {
    }

    public Tokens login(String username, String password) {
        List<FieldError> missing = new ArrayList<>();
        if (username == null) {
            missing.add(new FieldError("username", "is required"));
        }
        if (password == null) {
            missing.add(new FieldError("password", "is required"));
        }
        if (!missing.isEmpty()) {
            throw new InvalidRequestException(missing);
        }

        Optional<User> user = userRepository.findByUsernameIgnoreCase(username);
        if (user.isEmpty()) {
            matchesHash(new Password(password).normalized(), dummyHash);
            auditLog.loginFailed();
            throw new BadCredentialsException();
        }
        if (!passwordMatches(user.get(), new Password(password))) {
            auditLog.loginFailed();
            throw new BadCredentialsException();
        }
        IssuedToken token = tokenService.mint(user.get().id(), user.get().username());
        RefreshToken refresh = sessions.begin(user.get().id());
        auditLog.loggedIn(user.get().id());
        return new Tokens(token, refresh);
    }

    /** New tokens for {@code userId}, whose session {@code refresh} is of; null: the request had none. */
    public Tokens refresh(RefreshToken refresh, UUID userId) {
        if (refresh == null || userId == null) {
            throw new InvalidTokenException(true);
        }
        RefreshToken next = sessions.renew(refresh, userId).orElseThrow(() -> new InvalidTokenException(false));
        User user = userRepository.findById(userId).orElseThrow(() -> new InvalidTokenException(false));
        return new Tokens(tokenService.mint(user.id(), user.username()), next);
    }

    public void logout(RefreshToken refresh) {
        if (refresh != null) {
            sessions.end(refresh);
        }
    }

    /**
     * Always runs at least one bcrypt comparison so unknown users and wrong passwords take
     * about the same time. Passwords over 72 bytes can't have been registered (and Spring's
     * BCrypt rejects them), so a placeholder is compared instead.
     */
    private boolean passwordMatches(User user, Password raw) {
        Password normalized = raw.normalized();
        if (matchesHash(normalized, user.passwordHash())) {
            return true;
        }
        // Hashes made before #7 were taken from the raw bytes. Accept the raw form once and
        // upgrade the stored hash to the NFKC form (only possible if that form fits bcrypt).
        if (!raw.equals(normalized) && matchesHash(raw, user.passwordHash())) {
            if (normalized.fitsBcrypt()) {
                userRepository.updatePasswordHash(user.id(), encoder.encode(normalized.value()));
                auditLog.passwordHashUpgraded(user.id());
            }
            return true;
        }
        return false;
    }

    private boolean matchesHash(Password password, String hash) {
        boolean fits = password.fitsBcrypt();
        return encoder.matches(fits ? password.value() : "", hash) && fits;
    }

    public User currentUser(String bearerToken) {
        if (bearerToken == null) {
            throw new InvalidTokenException(true);
        }
        return tokenService.verify(bearerToken)
                .flatMap(verifiedToken -> userRepository.findById(verifiedToken.userId()))
                .orElseThrow(() -> new InvalidTokenException(false));
    }
}
