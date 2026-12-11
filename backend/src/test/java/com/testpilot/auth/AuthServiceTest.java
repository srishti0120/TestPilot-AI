package com.testpilot.auth;

import com.testpilot.auth.dto.AuthResponse;
import com.testpilot.auth.dto.LoginRequest;
import com.testpilot.auth.dto.RegisterRequest;
import com.testpilot.common.BadRequestException;
import com.testpilot.common.UnauthorizedException;
import com.testpilot.config.AppProperties;
import com.testpilot.security.AuthenticatedUser;
import com.testpilot.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        AppProperties props = new AppProperties();
        props.getJwt().setSecret("unit-test-secret-key-with-sufficient-length-2026");
        props.getJwt().setExpirationMs(60000L);
        jwtService = new JwtService(props);
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registersNewUserAndGeneratesValidJwt() {
        when(userRepository.existsByEmailIgnoreCase("dev@testpilot.ai")).thenReturn(false);
        when(userRepository.save(any(UserEntity.class))).thenAnswer(inv -> {
            UserEntity u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });

        AuthResponse response = authService.register(new RegisterRequest("Ada Lovelace", "Dev@TestPilot.ai", "StrongPass123!"));

        assertNotNull(response.token());
        assertEquals("dev@testpilot.ai", response.user().email());
        assertEquals(Role.USER, response.user().role());
        assertEquals("dev@testpilot.ai", jwtService.extractEmail(response.token()));
    }

    @Test
    void rejectsDuplicateRegistration() {
        when(userRepository.existsByEmailIgnoreCase("dev@testpilot.ai")).thenReturn(true);
        assertThrows(BadRequestException.class,
                () -> authService.register(new RegisterRequest("Ada", "dev@testpilot.ai", "StrongPass123!")));
        verify(userRepository, never()).save(any());
    }

    @Test
    void authenticatesValidCredentialsAndRejectsWrongPassword() {
        UserEntity user = new UserEntity();
        user.setId(UUID.randomUUID());
        user.setEmail("dev@testpilot.ai");
        user.setFullName("Ada");
        user.setRole(Role.USER);
        user.setPasswordHash(passwordEncoder.encode("StrongPass123!"));

        when(userRepository.findByEmailIgnoreCase("dev@testpilot.ai")).thenReturn(Optional.of(user));

        AuthResponse loginOk = authService.login(new LoginRequest("dev@testpilot.ai", "StrongPass123!"));
        assertTrue(jwtService.isTokenValid(loginOk.token(), new AuthenticatedUser(user)));

        assertThrows(UnauthorizedException.class,
                () -> authService.login(new LoginRequest("dev@testpilot.ai", "WrongPassword")));
    }
}
