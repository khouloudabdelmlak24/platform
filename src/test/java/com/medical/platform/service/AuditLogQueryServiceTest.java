package com.medical.platform.service;

import com.medical.platform.dto.AuditLogPage;
import com.medical.platform.entity.AuditLog;
import com.medical.platform.entity.User;
import com.medical.platform.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditLogQueryServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogQueryService service;

    private void stubEmptyResult() {
        when(auditLogRepository.search(anyString(), anyString(), any(), any(), any(Pageable.class)))
                .thenReturn(Page.empty());
    }

    @Test
    void sizeIsCappedAt100() {
        stubEmptyResult();

        service.search(null, null, null, null, 0, 500);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(auditLogRepository).search(anyString(), anyString(), any(), any(), pageable.capture());
        assertEquals(100, pageable.getValue().getPageSize());
    }

    @Test
    void negativePageAndZeroSizeAreCorrected() {
        stubEmptyResult();

        service.search(null, null, null, null, -3, 0);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(auditLogRepository).search(anyString(), anyString(), any(), any(), pageable.capture());
        assertEquals(0, pageable.getValue().getPageNumber());
        assertEquals(1, pageable.getValue().getPageSize());
    }

    @Test
    void nullFiltersBecomeEmptyAndOthersAreTrimmed() {
        stubEmptyResult();

        service.search(" LOGIN ", "   ", null, null, 0, 20);

        ArgumentCaptor<String> action = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> email = ArgumentCaptor.forClass(String.class);
        verify(auditLogRepository).search(action.capture(), email.capture(), any(), any(), any(Pageable.class));
        assertEquals("LOGIN", action.getValue());
        assertEquals("", email.getValue());
    }

    @Test
    void endDateIsInclusiveOfTheWholeLastDay() {
        stubEmptyResult();

        service.search(null, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5), 0, 20);

        ArgumentCaptor<LocalDateTime> from = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> to = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(auditLogRepository).search(anyString(), anyString(), from.capture(), to.capture(), any(Pageable.class));
        assertEquals(LocalDateTime.of(2026, 12, 1, 0, 0), from.getValue());
        assertEquals(LocalDateTime.of(2026, 12, 6, 0, 0), to.getValue());
    }

    @Test
    void entriesAreMappedWithoutExposingTheUser() {
        User user = new User();
        user.setFirstName("Sami");
        user.setLastName("Ben Ali");
        user.setEmail("patient@sante.tn");

        AuditLog withUser = new AuditLog();
        withUser.setId(1L);
        withUser.setUser(user);
        withUser.setAction("LOGIN");
        withUser.setTimestamp(LocalDateTime.of(2026, 12, 5, 10, 0));

        AuditLog withoutUser = new AuditLog();
        withoutUser.setId(2L);
        withoutUser.setAction("LOGIN_FAILED");
        withoutUser.setTimestamp(LocalDateTime.of(2026, 12, 5, 10, 1));

        when(auditLogRepository.search(anyString(), anyString(), any(), any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(withUser, withoutUser)));

        AuditLogPage result = service.search(null, null, null, null, 0, 20);

        assertEquals(2, result.content().size());
        assertEquals("Sami Ben Ali", result.content().get(0).userName());
        assertEquals("patient@sante.tn", result.content().get(0).userEmail());
        assertNull(result.content().get(1).userName());
        assertNull(result.content().get(1).userEmail());
    }
}