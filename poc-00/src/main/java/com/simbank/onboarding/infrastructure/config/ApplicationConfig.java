package com.simbank.onboarding.infrastructure.config;

import com.simbank.onboarding.application.OnboardingApplicationService;
import com.simbank.onboarding.domain.port.CustomerRepository;
import com.simbank.onboarding.domain.port.KycVerificationPort;
import com.simbank.onboarding.domain.port.NotificationPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration for application services.
 * Wires domain services with infrastructure adapters.
 */
@Configuration
public class ApplicationConfig {
    
    @Bean
    public OnboardingApplicationService onboardingApplicationService(
        CustomerRepository customerRepository,
        KycVerificationPort kycVerificationPort,
        NotificationPort notificationPort
    ) {
        return new OnboardingApplicationService(
            customerRepository,
            kycVerificationPort,
            notificationPort
        );
    }
}

// Made with Bob