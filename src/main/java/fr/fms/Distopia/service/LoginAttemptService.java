package fr.fms.Distopia.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;

/**
 * Protects the login form against brute force attacks
 * <p>
 * Failed logins are counted per username. After {@link #MAX_FAILED_ATTEMPTS} failures,
 * the username is blocked for {@link #BLOCK_DURATION}: the login form is refused before
 * the password is even checked. A successful login resets the counter
 * <p>
 * Counters live in a bounded in-memory Caffeine cache: they disappear on their own
 * {@link #BLOCK_DURATION} after the last failure, and an attacker trying many usernames
 * cannot fill the memory
 */
@Service
public class LoginAttemptService {

    private static final Logger logger = LoggerFactory.getLogger(LoginAttemptService.class);

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration BLOCK_DURATION = Duration.ofMinutes(15);
    private static final long MAX_TRACKED_USERNAMES = 10_000;

    private final Cache<String, Integer> failedAttempts;

    /**
     * Creates the service with the system clock
     */
    public LoginAttemptService() {
        this(Ticker.systemTicker());
    }

    /**
     * Creates the service with a given clock, so tests can move time forward
     *
     * @param ticker the time source used for the expiration of the counters
     */
    LoginAttemptService(Ticker ticker) {
        this.failedAttempts = Caffeine.newBuilder()
                .expireAfterWrite(BLOCK_DURATION)
                .maximumSize(MAX_TRACKED_USERNAMES)
                .ticker(ticker)
                .build();
    }

    /**
     * Records a failed login for the given username
     *
     * @param username the username typed in the login form
     */
    public void loginFailed(String username) {
        String key = normalize(username);
        if (key.isEmpty()) {
            return;
        }
        int attempts = failedAttempts.asMap().merge(key, 1, Integer::sum);
        if (attempts == MAX_FAILED_ATTEMPTS) {
            logger.warn("login blocked for {} minutes after {} failed attempts",
                    BLOCK_DURATION.toMinutes(), MAX_FAILED_ATTEMPTS);
        }
    }

    /**
     * Clears the failed logins of the given username
     *
     * @param username the username that logged in successfully
     */
    public void loginSucceeded(String username) {
        failedAttempts.invalidate(normalize(username));
    }

    /**
     * Tells whether the given username is currently blocked
     *
     * @param username the username typed in the login form
     * @return true when the username reached {@link #MAX_FAILED_ATTEMPTS} failures
     * less than {@link #BLOCK_DURATION} ago
     */
    public boolean isBlocked(String username) {
        Integer attempts = failedAttempts.getIfPresent(normalize(username));
        return attempts != null && attempts >= MAX_FAILED_ATTEMPTS;
    }

    /**
     * Counts a failed login published by Spring Security (wrong password or unknown username)
     *
     * @param event the authentication failure event
     */
    @EventListener
    public void onAuthenticationFailure(AuthenticationFailureBadCredentialsEvent event) {
        loginFailed(event.getAuthentication().getName());
    }

    /**
     * Resets the counter when Spring Security publishes a successful login
     *
     * @param event the authentication success event
     */
    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        loginSucceeded(event.getAuthentication().getName());
    }

    /**
     * Normalizes a username so that "Admin" and "admin " share the same counter
     *
     * @param username the raw username
     * @return the trimmed lower-case username, or an empty string
     */
    private static String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
