package com.simbank.onboarding.domain.model;

import com.simbank.onboarding.domain.exception.InvalidStateException;
import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for OnboardingApplication aggregate root.
 * BR-002: Domain invariants and state transitions.
 */
class OnboardingApplicationTest {
    
    @Test
    @DisplayName("BR-002: 應成功建立待審核申請")
    void should_create_pending_application() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        AccountType accountType = AccountType.SAVINGS;
        
        // When
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            accountType
        );
        
        // Then
        assertNotNull(application);
        assertEquals(ApplicationStatus.PENDING, application.getStatus());
        assertEquals(nationalId, application.getNationalId());
        assertEquals(phoneNumber, application.getPhoneNumber());
        assertEquals(accountType, application.getAccountType());
        assertNotNull(application.getId());
        assertNotNull(application.getCreatedAt());
        assertNull(application.getAccountNumber());
        assertNull(application.getApprovedAt());
    }
    
    @Test
    @DisplayName("BR-002: 核准申請應產生 AccountOpened 事件")
    void should_generate_event_when_approved() {
        // Given
        OnboardingApplication application = OnboardingApplication.create(
            NationalId.of("1234567890"),
            PhoneNumber.of("0912345678"),
            AccountType.SAVINGS
        );
        AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
        
        // When
        application.approve(accountNumber);
        
        // Then
        assertEquals(ApplicationStatus.APPROVED, application.getStatus());
        assertEquals(accountNumber, application.getAccountNumber());
        assertNotNull(application.getApprovedAt());
        
        // Verify domain event was generated
        assertEquals(1, application.getDomainEvents().size());
        assertEquals("AccountOpened", application.getDomainEvents().get(0).getEventType());
    }
    
    @Test
    @DisplayName("BR-002: 已核准申請不可再次核准")
    void should_throw_when_approve_already_approved() {
        // Given
        OnboardingApplication application = OnboardingApplication.create(
            NationalId.of("1234567890"),
            PhoneNumber.of("0912345678"),
            AccountType.SAVINGS
        );
        AccountNumber accountNumber1 = AccountNumber.generate(LocalDate.now(), 1);
        application.approve(accountNumber1);
        
        // When & Then
        AccountNumber accountNumber2 = AccountNumber.generate(LocalDate.now(), 2);
        assertThrows(InvalidStateException.class, () -> {
            application.approve(accountNumber2);
        });
    }
    
    @Test
    @DisplayName("BR-002: 已拒絕申請不可核准")
    void should_throw_when_approve_rejected() {
        // Given
        OnboardingApplication application = OnboardingApplication.create(
            NationalId.of("1234567890"),
            PhoneNumber.of("0912345678"),
            AccountType.SAVINGS
        );
        application.reject("KYC failed");
        
        // When & Then
        AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
        assertThrows(InvalidStateException.class, () -> {
            application.approve(accountNumber);
        });
    }
    
    @Test
    @DisplayName("BR-003: 拒絕申請應變更狀態為 REJECTED")
    void should_change_status_when_rejected() {
        // Given
        OnboardingApplication application = OnboardingApplication.create(
            NationalId.of("1234567890"),
            PhoneNumber.of("0912345678"),
            AccountType.SAVINGS
        );
        
        // When
        application.reject("KYC verification failed");
        
        // Then
        assertEquals(ApplicationStatus.REJECTED, application.getStatus());
        assertNull(application.getAccountNumber());
        assertNull(application.getApprovedAt());
    }
}

// Made with Bob
