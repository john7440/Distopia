package fr.fms.Distopia.service;

import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptServiceTest {

    private final AtomicLong nanos = new AtomicLong();
    private LoginAttemptService loginAttemptService;

    @BeforeEach
    void setUp() {
        Ticker fakeTicker = nanos::get;
        loginAttemptService = new LoginAttemptService(fakeTicker);
    }

    private void failTimes(String username, int times) {
        for (int i = 0; i < times; i++) {
            loginAttemptService.loginFailed(username);
        }
    }

    private void advance(Duration duration) {
        nanos.addAndGet(duration.toNanos());
    }

    //-----tests for isBlocked()-----
    @Test
    @DisplayName("isBlocked() - not blocked below the maximum of failed attempts")
    void isBlocked_ShouldReturnFalseBelowMaximum() {
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS - 1);

        assertThat(loginAttemptService.isBlocked("john")).isFalse();
    }

    @Test
    @DisplayName("isBlocked() - blocked once the maximum of failed attempts is reached")
    void isBlocked_ShouldReturnTrueAtMaximum() {
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS);

        assertThat(loginAttemptService.isBlocked("john")).isTrue();
        assertThat(loginAttemptService.isBlocked("other")).isFalse();
    }

    @Test
    @DisplayName("isBlocked() - ignores case and surrounding spaces of the username")
    void isBlocked_ShouldIgnoreCaseAndSpaces() {
        failTimes(" John ", LoginAttemptService.MAX_FAILED_ATTEMPTS);

        assertThat(loginAttemptService.isBlocked("john")).isTrue();
    }

    @Test
    @DisplayName("isBlocked() - unblocked once the block duration is over")
    void isBlocked_ShouldReturnFalseAfterBlockDuration() {
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS);

        advance(LoginAttemptService.BLOCK_DURATION.minusSeconds(1));
        assertThat(loginAttemptService.isBlocked("john")).isTrue();

        advance(Duration.ofSeconds(2));
        assertThat(loginAttemptService.isBlocked("john")).isFalse();
    }

    @Test
    @DisplayName("isBlocked() - false for a null username")
    void isBlocked_ShouldReturnFalseForNullUsername() {
        loginAttemptService.loginFailed(null);

        assertThat(loginAttemptService.isBlocked(null)).isFalse();
    }

    //-----tests for loginSucceeded()-----
    @Test
    @DisplayName("loginSucceeded() - resets the failed attempts")
    void loginSucceeded_ShouldResetFailedAttempts() {
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS - 1);

        loginAttemptService.loginSucceeded("john");
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS - 1);

        assertThat(loginAttemptService.isBlocked("john")).isFalse();
    }

    //-----tests for onAuthenticationFailure() and onAuthenticationSuccess()-----
    @Test
    @DisplayName("onAuthenticationFailure() - counts the Spring Security failure events")
    void onAuthenticationFailure_ShouldCountFailures() {
        TestingAuthenticationToken attempt = new TestingAuthenticationToken("john", "wrong");

        for (int i = 0; i < LoginAttemptService.MAX_FAILED_ATTEMPTS; i++) {
            loginAttemptService.onAuthenticationFailure(
                    new AuthenticationFailureBadCredentialsEvent(attempt, new BadCredentialsException("bad")));
        }

        assertThat(loginAttemptService.isBlocked("john")).isTrue();
    }

    @Test
    @DisplayName("onAuthenticationSuccess() - resets the counter on a Spring Security success event")
    void onAuthenticationSuccess_ShouldResetCounter() {
        failTimes("john", LoginAttemptService.MAX_FAILED_ATTEMPTS - 1);

        loginAttemptService.onAuthenticationSuccess(
                new AuthenticationSuccessEvent(new TestingAuthenticationToken("john", "ok")));
        loginAttemptService.loginFailed("john");

        assertThat(loginAttemptService.isBlocked("john")).isFalse();
    }
}
