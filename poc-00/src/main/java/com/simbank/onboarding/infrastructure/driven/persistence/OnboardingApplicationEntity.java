package com.simbank.onboarding.infrastructure.driven.persistence;

import com.simbank.onboarding.domain.model.AccountType;
import com.simbank.onboarding.domain.model.ApplicationStatus;
import com.simbank.onboarding.domain.model.OnboardingApplication;
import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/**
 * JPA Entity for OnboardingApplication.
 * Maps domain aggregate to database table.
 * This is infrastructure concern - domain layer doesn't know about JPA.
 */
@Entity
@Table(name = "onboarding_applications")
public class OnboardingApplicationEntity {
    
    @Id
    private UUID id;
    
    @Column(name = "national_id", nullable = false, unique = true)
    private String nationalId;
    
    @Column(name = "phone_number", nullable = false)
    private String phoneNumber;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false)
    private AccountType accountType;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ApplicationStatus status;
    
    @Column(name = "account_number")
    private String accountNumber;
    
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    
    @Column(name = "approved_at")
    private Instant approvedAt;
    
    // JPA requires no-arg constructor
    protected OnboardingApplicationEntity() {
    }
    
    /**
     * Convert domain object to JPA entity.
     * 
     * @param domain the domain OnboardingApplication
     * @return JPA entity
     */
    public static OnboardingApplicationEntity fromDomain(OnboardingApplication domain) {
        OnboardingApplicationEntity entity = new OnboardingApplicationEntity();
        entity.id = domain.getId();
        entity.nationalId = domain.getNationalId().getValue();
        entity.phoneNumber = domain.getPhoneNumber().getValue();
        entity.accountType = domain.getAccountType();
        entity.status = domain.getStatus();
        entity.accountNumber = domain.getAccountNumber() != null 
            ? domain.getAccountNumber().getValue() 
            : null;
        entity.createdAt = domain.getCreatedAt();
        entity.approvedAt = domain.getApprovedAt();
        return entity;
    }
    
    /**
     * Convert JPA entity to domain object.
     * Uses reflection to reconstruct domain aggregate since it has private constructor.
     * 
     * @return domain OnboardingApplication
     */
    public OnboardingApplication toDomain() {
        try {
            // Create domain object using reflection to bypass private constructor
            var constructor = OnboardingApplication.class.getDeclaredConstructor(
                UUID.class,
                NationalId.class,
                PhoneNumber.class,
                AccountType.class,
                ApplicationStatus.class,
                Instant.class
            );
            constructor.setAccessible(true);
            
            OnboardingApplication application = constructor.newInstance(
                this.id,
                NationalId.of(this.nationalId),
                PhoneNumber.of(this.phoneNumber),
                this.accountType,
                this.status,
                this.createdAt
            );
            
            // Set account number and approved at if present
            if (this.accountNumber != null) {
                var approveMethod = OnboardingApplication.class.getDeclaredMethod(
                    "approve",
                    AccountNumber.class
                );
                // We need to set fields directly since approve() changes status
                var accountNumberField = OnboardingApplication.class.getDeclaredField("accountNumber");
                accountNumberField.setAccessible(true);
                accountNumberField.set(application, AccountNumber.of(this.accountNumber));
                
                if (this.approvedAt != null) {
                    var approvedAtField = OnboardingApplication.class.getDeclaredField("approvedAt");
                    approvedAtField.setAccessible(true);
                    approvedAtField.set(application, this.approvedAt);
                }
            }
            
            return application;
        } catch (Exception e) {
            throw new RuntimeException("Failed to convert entity to domain object", e);
        }
    }
    
    // Getters for JPA
    
    public UUID getId() {
        return id;
    }
    
    public String getNationalId() {
        return nationalId;
    }
    
    public String getPhoneNumber() {
        return phoneNumber;
    }
    
    public AccountType getAccountType() {
        return accountType;
    }
    
    public ApplicationStatus getStatus() {
        return status;
    }
    
    public String getAccountNumber() {
        return accountNumber;
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    public Instant getApprovedAt() {
        return approvedAt;
    }
}

// Made with Bob