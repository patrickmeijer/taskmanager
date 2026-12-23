package com.patrick.taskmanager.auth;

import com.patrick.taskmanager.exception.InvalidCredentialsException;
import com.patrick.taskmanager.exception.InvalidRefreshTokenException;
import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class AuthService {
    private static final Logger logger = LoggerFactory.getLogger(AuthService.class);

    private final long accessTokenExpirationMs;
    private final UserService userService;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final LoginRateLimiterService loginRateLimiterService;
    private final String dummyPasswordHash;

    public AuthService(UserService userService,
                       JwtService jwtService,
                       PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokenService,
                       LoginRateLimiterService loginRateLimiterService,
                       @Value("${app.jwt.access-token-expiration-ms}") long accessTokenExpirationMs) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.loginRateLimiterService = loginRateLimiterService;
        this.accessTokenExpirationMs = accessTokenExpirationMs;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    public AuthResponseDTO login(AuthRequestDTO request, String clientIp) {
        loginRateLimiterService.registerAttempt(clientIp, request.username());
        User user = authenticateUser(request.username(), request.password(), clientIp);
        loginRateLimiterService.recordSuccess(request.username());

        logger.info("Successful login for user {}", request.username());

        String accessToken = jwtService.generateToken(user.getUsername(), user.getRole());
        RefreshToken refreshToken = refreshTokenService.createRefreshToken(user.getId());

        return buildAuthResponse(accessToken, refreshToken.getToken());
    }

    public AuthResponseDTO refreshToken(RefreshTokenRequestDTO request) {
        return refreshTokenService.findByToken(request.refreshToken())
                .map(refreshTokenService::verifyExpiration)
                .map(oldToken -> {
                    User user = userService.findUserByIdOrThrow(oldToken.getUserId());
                    RefreshToken newRefreshToken = refreshTokenService.rotateRefreshToken(oldToken);
                    String newAccessToken = jwtService.generateToken(user.getUsername(), user.getRole());

                    return buildAuthResponse(newAccessToken, newRefreshToken.getToken());
                })
                .orElseThrow(() -> new InvalidRefreshTokenException("Refresh token not found"));
    }

    private User authenticateUser(String username, String rawPassword, String clientIp) {
        Optional<User> userOpt =  userService.findByUsername(username);

        String hashToVerify = userOpt.map(User::getPassword).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(rawPassword, hashToVerify);

        if (userOpt.isEmpty() || !passwordMatches) {
            String reason = userOpt.isEmpty() ? "unknown username" : "incorrect password";
            logger.warn("Authentication failed ({}) for '{}' from IP {}", reason, username, clientIp);
            throw new InvalidCredentialsException();
        }

        return userOpt.orElseThrow();
    }

    private AuthResponseDTO buildAuthResponse(String accessToken, String refreshToken) {
        return new AuthResponseDTO(accessToken, refreshToken, accessTokenExpirationMs / 1000);
    }
}
