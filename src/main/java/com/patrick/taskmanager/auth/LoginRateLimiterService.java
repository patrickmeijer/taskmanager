package com.patrick.taskmanager.auth;

import com.patrick.taskmanager.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Service
class LoginRateLimiterService {

    private static final String IP_KEY_PREFIX = "rate_limit:login:ip:";
    private static final String USER_KEY_PREFIX = "rate_limit:login:user:";

    private final StringRedisTemplate redis;
    private final int maxAttemptsPerUser;
    private final int maxAttemptsPerIp;
    private final long durationSeconds;

    public LoginRateLimiterService(
            StringRedisTemplate redis,
            @Value("${app.rate-limit.login.max-attempts-per-user:5}") int maxAttemptsPerUser,
            @Value("${app.rate-limit.login.max-attempts-per-ip:30}") int maxAttemptsPerIp,
            @Value("${app.rate-limit.login.duration-seconds:900}") long durationSeconds) {
        this.redis = redis;
        this.maxAttemptsPerUser = maxAttemptsPerUser;
        this.maxAttemptsPerIp = maxAttemptsPerIp;
        this.durationSeconds = durationSeconds;
    }

    public void registerAttempt(String clientIp, String username) {
        long ipRetryAfter = countAttempt(IP_KEY_PREFIX + clientIp, maxAttemptsPerIp);
        long userRetryAfter = countAttempt(USER_KEY_PREFIX + username.trim().toLowerCase(Locale.ROOT), maxAttemptsPerUser);

        if (ipRetryAfter > 0 || userRetryAfter > 0) {
            throw new RateLimitExceededException(Math.max(ipRetryAfter, userRetryAfter));
        }
    }

    public void recordSuccess(String username) {
        redis.delete(USER_KEY_PREFIX + username.trim().toLowerCase(Locale.ROOT));
    }

    private long countAttempt(String key, int maxAttempts) {
        Long attempts = redis.opsForValue().increment(key);
        if (attempts != null && attempts == 1) {
            redis.expire(key, Duration.ofSeconds(durationSeconds));
        }
        if (attempts != null && attempts > maxAttempts) {
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            return (ttl != null && ttl > 0) ? ttl : durationSeconds;
        }
        return 0;
    }
}
