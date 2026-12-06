package com.medical.platform.service;

import com.medical.platform.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupJobTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenCleanupJob job;

    @Test
    void purgeDeletesExpiredTokens() {
        when(refreshTokenRepository.deleteExpired(any(LocalDateTime.class))).thenReturn(3);

        job.purgeExpiredTokens();

        verify(refreshTokenRepository).deleteExpired(any(LocalDateTime.class));
    }
}