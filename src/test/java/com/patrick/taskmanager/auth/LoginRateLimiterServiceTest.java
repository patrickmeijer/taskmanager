package com.patrick.taskmanager.auth;

import com.patrick.taskmanager.exception.RateLimitExceededException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoginRateLimiterServiceTest {

    private static final String IP = "192.168.1.1";
    private static final String USER = "testuser";
    private static final String IP_KEY = "rate_limit:login:ip:192.168.1.1";
    private static final String USER_KEY = "rate_limit:login:user:testuser";

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private LoginRateLimiterService service;

    @BeforeEach
    void setUp() {
        lenient().when(redis.opsForValue()).thenReturn(valueOperations);
        service = new LoginRateLimiterService(redis, 5, 12, 60);
    }

    private void givenCounters(long ipAttempts, long userAttempts) {
        when(valueOperations.increment(IP_KEY)).thenReturn(ipAttempts);
        when(valueOperations.increment(USER_KEY)).thenReturn(userAttempts);
    }

    @Test
    void whenFirstAttempt_thenSetsExpiryOnBothKeysAndNeverCallsGetExpire() {
        givenCounters(1L, 1L);

        assertDoesNotThrow(() -> service.registerAttempt(IP, USER));

        verify(redis).expire(IP_KEY, Duration.ofSeconds(60));
        verify(redis).expire(USER_KEY, Duration.ofSeconds(60));
        verify(redis, never()).getExpire(anyString(), any(TimeUnit.class));
    }

    @Test
    void whenBelowLimitAndExactlyAtLimit_thenAllowedAndNoExpiryChanges() {
        givenCounters(2L, 2L);
        assertDoesNotThrow(() -> service.registerAttempt(IP, USER));
        verify(redis, never()).expire(anyString(), any(Duration.class));
        verify(redis, never()).getExpire(anyString(), any(TimeUnit.class));

        givenCounters(12L, 5L);
        assertDoesNotThrow(() -> service.registerAttempt(IP, USER));
        verify(redis, never()).expire(anyString(), any(Duration.class));
        verify(redis, never()).getExpire(anyString(), any(TimeUnit.class));
    }

    @Test
    void whenUserLimitExceeded_thenThrowsWithTtlFromGetExpire() {
        givenCounters(2L, 6L);
        when(redis.getExpire(USER_KEY, TimeUnit.SECONDS)).thenReturn(45L);

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> service.registerAttempt(IP, USER));

        assertEquals(45L, ex.getRetryAfterSeconds());
        verify(redis, never()).getExpire(eq(IP_KEY), any(TimeUnit.class));
    }

    @Test
    void whenIpLimitExceeded_thenThrowsWithTtlFromGetExpire() {
        givenCounters(13L, 2L);
        when(redis.getExpire(IP_KEY, TimeUnit.SECONDS)).thenReturn(50L);

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> service.registerAttempt(IP, USER));

        assertEquals(50L, ex.getRetryAfterSeconds());
        verify(redis, never()).getExpire(eq(USER_KEY), any(TimeUnit.class));
    }

    @Test
    void whenBothLimitsExceeded_thenThrowsWithLargerTtl() {
        givenCounters(13L, 6L);
        when(redis.getExpire(IP_KEY, TimeUnit.SECONDS)).thenReturn(30L);
        when(redis.getExpire(USER_KEY, TimeUnit.SECONDS)).thenReturn(45L);

        RateLimitExceededException ex1 = assertThrows(RateLimitExceededException.class,
                () -> service.registerAttempt(IP, USER));

        assertEquals(45L, ex1.getRetryAfterSeconds());

        when(redis.getExpire(IP_KEY, TimeUnit.SECONDS)).thenReturn(55L);
        when(redis.getExpire(USER_KEY, TimeUnit.SECONDS)).thenReturn(20L);

        RateLimitExceededException ex2 = assertThrows(RateLimitExceededException.class,
                () -> service.registerAttempt(IP, USER));

        assertEquals(55L, ex2.getRetryAfterSeconds());
    }

    @Test
    void whenUsernameHasWhitespaceOrUppercase_thenNormalizedKeyIsUsed() {
        givenCounters(2L, 2L);

        assertDoesNotThrow(() -> service.registerAttempt(IP, "  TestUser "));

        verify(valueOperations).increment(USER_KEY);
    }

    @Test
    void whenRecordSuccess_thenDeletesOnlyNormalizedUserKeyNeverIpKey() {
        service.recordSuccess("  TestUser ");

        verify(redis).delete(USER_KEY);
        verify(redis, never()).delete(IP_KEY);
    }
}
