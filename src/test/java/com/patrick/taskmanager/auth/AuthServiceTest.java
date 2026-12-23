package com.patrick.taskmanager.auth;

import com.patrick.taskmanager.exception.InvalidCredentialsException;
import com.patrick.taskmanager.exception.InvalidRefreshTokenException;
import com.patrick.taskmanager.exception.RateLimitExceededException;
import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserRole;
import com.patrick.taskmanager.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String DUMMY_HASH = "dummy-hash";

    @Mock
    private UserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private RefreshTokenService refreshTokenService;

    @Mock
    private LoginRateLimiterService loginRateLimiterService;

    private AuthService authService;

    private AuthRequestDTO authRequest;
    private User testUser;
    private final String clientIp = "127.0.0.1";

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(anyString())).thenReturn(DUMMY_HASH);

        authService = new AuthService(userService, jwtService, passwordEncoder, refreshTokenService, loginRateLimiterService, 3600000L);

        authRequest = new AuthRequestDTO("testuser", "password");

        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setPassword("encodedPassword");
        testUser.setRole(UserRole.ROLE_USER);
    }

    @Test
    void whenCredentialsAreValid_thenLoginSuccess() {
        String dummyAccessToken = "dummy-jwt-token";
        String dummyRefreshToken = "dummy-refresh-token";

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken(dummyRefreshToken);

        when(userService.findByUsername(authRequest.username())).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches(authRequest.password(), testUser.getPassword())).thenReturn(true);
        when(jwtService.generateToken(testUser.getUsername(), testUser.getRole())).thenReturn(dummyAccessToken);
        when(refreshTokenService.createRefreshToken(testUser.getId())).thenReturn(refreshToken);

        AuthResponseDTO response = authService.login(authRequest, clientIp);

        assertNotNull(response, "Login response should not be null on success");
        assertEquals(dummyAccessToken, response.accessToken());
        assertEquals(dummyRefreshToken, response.refreshToken());
        assertEquals(3600L, response.expiresInSeconds());

        verify(loginRateLimiterService).registerAttempt(clientIp, authRequest.username());
        verify(userService).findByUsername(authRequest.username());
        verify(passwordEncoder).matches(authRequest.password(), testUser.getPassword());
        verify(loginRateLimiterService).recordSuccess(authRequest.username());
        verify(jwtService).generateToken(testUser.getUsername(), testUser.getRole());
        verify(refreshTokenService).createRefreshToken(testUser.getId());
    }

    @Test
    void whenPasswordIsIncorrect_thenThrowInvalidCredentialsException() {
        when(userService.findByUsername(authRequest.username())).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches(authRequest.password(), testUser.getPassword())).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
            () -> authService.login(authRequest, clientIp),
            "Should throw InvalidCredentialsException when password is incorrect");

        verify(loginRateLimiterService).registerAttempt(clientIp, authRequest.username());
        verify(loginRateLimiterService, never()).recordSuccess(anyString());
        verify(jwtService, never()).generateToken(anyString(), any());
    }

    @Test
    void whenUserNotFound_thenThrowInvalidCredentialsExceptionAndStillCheckDummyHash() {
        when(userService.findByUsername(authRequest.username())).thenReturn(Optional.empty());
        when(passwordEncoder.matches(authRequest.password(), DUMMY_HASH)).thenReturn(false);

        assertThrows(InvalidCredentialsException.class,
                () -> authService.login(authRequest, clientIp),
                "Unknown user should give the same exception as a wrong password");

        verify(loginRateLimiterService).registerAttempt(clientIp, authRequest.username());
        verify(loginRateLimiterService, never()).recordSuccess(anyString());
        // protects the timing behaviour: a password check must happen even for unknown users
        verify(passwordEncoder).matches(authRequest.password(), DUMMY_HASH);
        verify(jwtService, never()).generateToken(anyString(), any());
        verify(refreshTokenService, never()).createRefreshToken(anyLong());
    }

    @Test
    void whenRateLimitExceeded_thenThrowExceptionAndSkipAuthentication() {
        doThrow(new RateLimitExceededException(60L))
                .when(loginRateLimiterService).registerAttempt(clientIp, authRequest.username());

        RateLimitExceededException ex = assertThrows(RateLimitExceededException.class,
                () -> authService.login(authRequest, clientIp));

        assertEquals(60L, ex.getRetryAfterSeconds());
        verify(userService, never()).findByUsername(anyString());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(loginRateLimiterService, never()).recordSuccess(anyString());
    }

    @Test
    void whenRefreshTokenIsValid_thenReturnNewTokens() {
        RefreshToken oldToken = new RefreshToken();
        oldToken.setToken("old-refresh-token");
        oldToken.setUserId(testUser.getId());

        RefreshToken newToken = new RefreshToken();
        newToken.setToken("new-refresh-token");

        when(refreshTokenService.findByToken("old-refresh-token")).thenReturn(Optional.of(oldToken));
        when(refreshTokenService.verifyExpiration(oldToken)).thenReturn(oldToken);
        when(userService.findUserByIdOrThrow(testUser.getId())).thenReturn(testUser);
        when(refreshTokenService.rotateRefreshToken(oldToken)).thenReturn(newToken);
        when(jwtService.generateToken(testUser.getUsername(), testUser.getRole())).thenReturn("new-access-token");

        AuthResponseDTO response = authService.refreshToken(new RefreshTokenRequestDTO("old-refresh-token"));

        assertEquals("new-access-token", response.accessToken());
        assertEquals("new-refresh-token", response.refreshToken());
        verify(userService).findUserByIdOrThrow(testUser.getId());
    }

    @Test
    void whenRefreshTokenUnknown_thenThrowInvalidRefreshTokenException() {
        when(refreshTokenService.findByToken("nope")).thenReturn(Optional.empty());

        assertThrows(InvalidRefreshTokenException.class,
                () -> authService.refreshToken(new RefreshTokenRequestDTO("nope")));
    }
}
