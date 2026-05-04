package com.simbank.onboarding.application;

import com.simbank.onboarding.domain.exception.DuplicateOnboardingException;
import com.simbank.onboarding.domain.exception.KycVerificationFailedException;
import com.simbank.onboarding.domain.model.AccountType;
import com.simbank.onboarding.domain.model.OnboardingApplication;
import com.simbank.onboarding.domain.port.CustomerRepository;
import com.simbank.onboarding.domain.port.KycVerificationPort;
import com.simbank.onboarding.domain.port.NotificationPort;
import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.KycVerificationResult;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Application Service: Onboarding Application Service
 * Orchestrates use cases by coordinating domain objects and ports.
 * This is the entry point for onboarding business logic.
 */
public class OnboardingApplicationService {
    
    private final CustomerRepository customerRepository;
    private final KycVerificationPort kycVerificationPort;
    private final NotificationPort notificationPort;
    public OnboardingApplicationService(
        CustomerRepository customerRepository,
        KycVerificationPort kycVerificationPort,
        NotificationPort notificationPort
    ) {
        this.customerRepository = customerRepository;
        this.kycVerificationPort = kycVerificationPort;
        this.notificationPort = notificationPort;
    }
    
    /**
     * Process onboarding request.
     * BR-001: create aggregate with validated value objects.
     * BR-002: reject duplicates.
     * BR-003: verify KYC.
     * BR-004: generate account number, approve, save, and publish notification event.
     *
     * @param nationalId customer's national ID
     * @param phoneNumber customer's phone number
     * @param accountType type of account to open
     * @return generated account number
     */
    public AccountNumber processOnboarding(
        NationalId nationalId,
        PhoneNumber phoneNumber,
        AccountType accountType
    ) {
        OnboardingApplication application = OnboardingApplication.create(
            nationalId,
            phoneNumber,
            accountType
        );

        if (customerRepository.existsByNationalId(nationalId)) {
            throw new DuplicateOnboardingException(
                "Duplicate onboarding application for national ID: " + nationalId.getValue()
            );
        }

        KycVerificationResult verificationResult = kycVerificationPort.verify(nationalId);
        if (verificationResult.isFailed()) {
            throw new KycVerificationFailedException(
                verificationResult.getReason() != null
                    ? verificationResult.getReason()
                    : "KYC verification failed"
            );
        }

        if (!verificationResult.isPassed()) {
            throw new KycVerificationFailedException(
                "KYC verification not approved, status: " + verificationResult.getStatus()
            );
        }

        AccountNumber accountNumber = AccountNumber.generate(LocalDate.now(), 1);
        application.approve(accountNumber);
        customerRepository.save(application);
        application.getDomainEvents().forEach(notificationPort::publish);
        application.clearDomainEvents();

        return accountNumber;
    }
    
    /**
     * Get application by ID.
     * 
     * @param applicationId the application ID
     * @return the application if found
     */
    public OnboardingApplication getApplication(UUID applicationId) {
        // TODO: STEP 4 - Implement retrieval logic
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
}

// Made with Bob
