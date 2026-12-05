package com.medical.platform.service;

import com.medical.platform.dto.LoginRequest;
import com.medical.platform.entity.User;
import com.medical.platform.repository.DoctorRepository;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.UserRepository;
import com.medical.platform.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceLoginTest {

    @Mock private UserRepository userRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private DoctorRepository doctorRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private AuditService auditService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks
    private AuthService authService;

    private User user;
    private LoginRequest request;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setEmail("patient2@sante.tn");

        request = new LoginRequest();
        request.setEmail("patient2@sante.tn");
        request.setPassword("mauvais");
    }

    private void wrongPassword() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));
    }

    @Test
    void wrongPasswordIncrementsTheCounter() {
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.of(user));
        wrongPassword();

        assertThrows(BadCredentialsException.class, () -> authService.login(request, null));

        assertEquals(1, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
        verify(userRepository).save(user);
    }

    @Test
    void fifthFailureLocksTheAccount() {
        user.setFailedLoginAttempts(4);
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.of(user));
        wrongPassword();

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> authService.login(request, null));

        assertEquals(HttpStatus.LOCKED.value(), ex.getStatusCode().value());
        assertNotNull(user.getLockedUntil());
        assertEquals(0, user.getFailedLoginAttempts());
    }

    @Test
    void lockedAccountIsRejectedWithoutCheckingThePassword() {
        user.setLockedUntil(LocalDateTime.now().plusMinutes(10));
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.of(user));

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> authService.login(request, null));

        assertEquals(HttpStatus.LOCKED.value(), ex.getStatusCode().value());
        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    void successfulLoginResetsTheCounter() {
        user.setFailedLoginAttempts(3);
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt");

        authService.login(request, null);

        assertEquals(0, user.getFailedLoginAttempts());
        assertNull(user.getLockedUntil());
        verify(userRepository).save(user);
    }

    @Test
    void expiredLockDoesNotBlockLogin() {
        user.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt");

        authService.login(request, null);

        assertNull(user.getLockedUntil());
    }

    @Test
    void unknownEmailIsRejectedWithoutTouchingAnyUser() {
        when(userRepository.findByEmail("patient2@sante.tn")).thenReturn(Optional.empty());
        wrongPassword();

        assertThrows(BadCredentialsException.class, () -> authService.login(request, null));

        verify(userRepository, never()).save(any());
    }
}