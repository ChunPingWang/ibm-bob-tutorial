package com.simbank.onboarding.infrastructure.driven.persistence;

import com.simbank.onboarding.domain.model.AccountType;
import com.simbank.onboarding.domain.model.ApplicationStatus;
import com.simbank.onboarding.domain.model.OnboardingApplication;
import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test for JpaOnboardingRepository.
 * Uses @DataJpaTest to load only JPA components with in-memory H2 database.
 * Tests the repository adapter and entity mapping.
 */
@DataJpaTest
@Import(JpaOnboardingRepository.class)
class JpaRepositoryTest {
    
    @Autowired
    private JpaOnboardingRepository repository;
    
    @Test
    void should_return_false_when_customer_not_exists() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        
        // When
        boolean exists = repository.existsByNationalId(nationalId);
        
        // Then
        assertThat(exists).isFalse();
    }
    
    @Test
    void should_return_true_after_save() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.SAVINGS
        );
        
        // When
        repository.save(application);
        boolean exists = repository.existsByNationalId(nationalId);
        
        // Then
        assertThat(exists).isTrue();
    }
    
    @Test
    void should_persist_application() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.SAVINGS
        );
        
        // When
        OnboardingApplication saved = repository.save(application);
        
        // Then
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getNationalId()).isEqualTo(nationalId);
        assertThat(saved.getPhoneNumber()).isEqualTo(phoneNumber);
        assertThat(saved.getAccountType()).isEqualTo(AccountType.SAVINGS);
        assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(saved.getCreatedAt()).isNotNull();
    }
    
    @Test
    void should_find_by_national_id() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.CHECKING
        );
        repository.save(application);
        
        // When
        Optional<OnboardingApplication> found = repository.findByNationalId(nationalId);
        
        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getNationalId()).isEqualTo(nationalId);
        assertThat(found.get().getPhoneNumber()).isEqualTo(phoneNumber);
        assertThat(found.get().getAccountType()).isEqualTo(AccountType.CHECKING);
    }
    
    @Test
    void should_find_by_id() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.FIXED_DEPOSIT
        );
        OnboardingApplication saved = repository.save(application);
        
        // When
        Optional<OnboardingApplication> found = repository.findById(saved.getId());
        
        // Then
        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(saved.getId());
        assertThat(found.get().getNationalId()).isEqualTo(nationalId);
    }
    
    @Test
    void should_persist_approved_application_with_account_number() {
        // Given
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.SAVINGS
        );
        
        // Approve the application
        AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
        application.approve(accountNumber);
        
        // When
        OnboardingApplication saved = repository.save(application);
        
        // Then
        assertThat(saved.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(saved.getAccountNumber()).isEqualTo(accountNumber);
        assertThat(saved.getApprovedAt()).isNotNull();
        
        // Verify can retrieve with same state
        Optional<OnboardingApplication> found = repository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(found.get().getAccountNumber()).isEqualTo(accountNumber);
    }
    
    @Test
    void should_update_existing_application() {
        // Given - save initial application
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            AccountType.SAVINGS
        );
        OnboardingApplication saved = repository.save(application);
        
        // When - approve and save again
        AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
        saved.approve(accountNumber);
        OnboardingApplication updated = repository.save(saved);
        
        // Then
        assertThat(updated.getId()).isEqualTo(saved.getId());
        assertThat(updated.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(updated.getAccountNumber()).isEqualTo(accountNumber);
        
        // Verify only one record exists
        Optional<OnboardingApplication> found = repository.findByNationalId(nationalId);
        assertThat(found).isPresent();
        assertThat(found.get().getStatus()).isEqualTo(ApplicationStatus.APPROVED);
    }
}

// Made with Bob