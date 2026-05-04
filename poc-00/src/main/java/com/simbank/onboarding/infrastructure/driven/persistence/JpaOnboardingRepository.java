package com.simbank.onboarding.infrastructure.driven.persistence;

import com.simbank.onboarding.domain.model.OnboardingApplication;
import com.simbank.onboarding.domain.port.CustomerRepository;
import com.simbank.onboarding.domain.vo.NationalId;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

/**
 * JPA implementation of CustomerRepository port.
 * DRIVEN adapter - implements domain port using JPA/database.
 * Converts between domain objects and JPA entities.
 */
@Repository
public class JpaOnboardingRepository implements CustomerRepository {
    
    private final SpringDataOnboardingRepository springDataRepository;
    
    public JpaOnboardingRepository(SpringDataOnboardingRepository springDataRepository) {
        this.springDataRepository = springDataRepository;
    }
    
    @Override
    public Optional<OnboardingApplication> findById(UUID id) {
        return springDataRepository.findById(id)
            .map(OnboardingApplicationEntity::toDomain);
    }
    
    @Override
    public Optional<OnboardingApplication> findByNationalId(NationalId nationalId) {
        return springDataRepository.findByNationalId(nationalId.getValue())
            .map(OnboardingApplicationEntity::toDomain);
    }
    
    @Override
    public boolean existsByNationalId(NationalId nationalId) {
        return springDataRepository.existsByNationalId(nationalId.getValue());
    }
    
    @Override
    public OnboardingApplication save(OnboardingApplication application) {
        // Convert domain to entity
        OnboardingApplicationEntity entity = OnboardingApplicationEntity.fromDomain(application);
        
        // Save entity
        OnboardingApplicationEntity savedEntity = springDataRepository.save(entity);
        
        // Convert back to domain
        return savedEntity.toDomain();
    }
}

// Made with Bob
