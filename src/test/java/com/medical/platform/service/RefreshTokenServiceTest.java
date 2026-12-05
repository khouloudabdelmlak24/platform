package com.medical.platform.service;

import com.medical.platform.entity.RefreshToken;
import com.medical.platform.entity.User;
import com.medical.platform.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private RefreshTokenService service;

    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "refreshExpirationMs", 604_800_000L);
        user = new User();
        user.setId(7L);
        user.setEmail("patient@sante.tn");
    }

    private RefreshToken stored(boolean revoked, LocalDateTime expiresAt) {
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setRevoked(revoked);
        token.setExpiresAt(expiresAt);
        return token;
    }

    @Test
    void createStoresOnlyTheHashOfTheToken() {
        String raw = service.create(user);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(captor.capture());
        RefreshToken saved = captor.getValue();

        assertNotEquals(raw, saved.getTokenHash());
        assertEquals(64, saved.getTokenHash().length());
        assertEquals(RefreshTokenService.hash(raw), saved.getTokenHash());
        assertSame(user, saved.getUser());
        assertFalse(saved.isRevoked());
        assertTrue(saved.getExpiresAt().isAfter(LocalDateTime.now().plusDays(6)));
    }

    @Test
    void rotateRevokesTheOldTokenAndIssuesANewOne() {
        RefreshToken old = stored(false, LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("abc"))).thenReturn(Optional.of(old));

        RefreshTokenService.Rotated result = service.rotate("abc", null);

        assertTrue(old.isRevoked());
        assertNotNull(result.newToken());
        assertNotEquals("abc", result.newToken());
        assertSame(user, result.user());
        verify(refreshTokenRepository, times(2)).save(any(RefreshToken.class));
    }

    @Test
    void unknownTokenIsRejected() {
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.rotate("inconnu", null));

        assertEquals(HttpStatus.UNAUTHORIZED.value(), ex.getStatusCode().value());
    }

    @Test
    void expiredTokenIsRejectedAndRevoked() {
        RefreshToken expired = stored(false, LocalDateTime.now().minusMinutes(1));
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("abc"))).thenReturn(Optional.of(expired));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.rotate("abc", null));

        assertEquals(HttpStatus.UNAUTHORIZED.value(), ex.getStatusCode().value());
        assertTrue(expired.isRevoked());
    }

    @Test
    void reusedTokenRevokesEverySessionOfTheUser() {
        RefreshToken reused = stored(true, LocalDateTime.now().plusDays(1));
        when(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash("abc"))).thenReturn(Optional.of(reused));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.rotate("abc", null));

        assertEquals(HttpStatus.UNAUTHORIZED.value(), ex.getStatusCode().value());
        verify(refreshTokenRepository).revokeAllByUserId(7L);
        verify(auditService).log(eq(user), eq("TOKEN_REUSE_DETECTED"), anyString(), anyString(), any());
    }
}