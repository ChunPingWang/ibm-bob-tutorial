package com.simbank.onboarding.application;

import com.simbank.onboarding.domain.exception.DuplicateOnboardingException;
import com.simbank.onboarding.domain.exception.InvalidNationalIdException;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OnboardingApplicationServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private KycVerificationPort kycVerificationPort;

    @Mock
    private NotificationPort notificationPort;

    @InjectMocks
    private OnboardingApplicationService service;

    @Test
    void should_throw_when_invalid_national_id() {
        assertThrows(InvalidNationalIdException.class, () ->
            service.processOnboarding(
                NationalId.of("invalid"),
                PhoneNumber.of("0912345678"),
                AccountType.SAVINGS
            )
        );

        verifyNoInteractions(customerRepository, kycVerificationPort, notificationPort);
    }

    @Test
    void should_throw_when_duplicate_customer() {
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        when(customerRepository.existsByNationalId(nationalId)).thenReturn(true);

        assertThrows(DuplicateOnboardingException.class, () ->
            service.processOnboarding(nationalId, phoneNumber, AccountType.SAVINGS)
        );

        verify(customerRepository).existsByNationalId(nationalId);
        verifyNoInteractions(kycVerificationPort, notificationPort);
        verify(customerRepository, never()).save(any(OnboardingApplication.class));
    }

    @Test
    void should_throw_when_kyc_rejected() {
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        when(customerRepository.existsByNationalId(nationalId)).thenReturn(false);
        when(kycVerificationPort.verify(nationalId)).thenReturn(KycVerificationResult.fail("BR-003 rejected"));

        assertThrows(KycVerificationFailedException.class, () ->
            service.processOnboarding(nationalId, phoneNumber, AccountType.SAVINGS)
        );

        verify(customerRepository).existsByNationalId(nationalId);
        verify(kycVerificationPort).verify(nationalId);
        verify(customerRepository, never()).save(any(OnboardingApplication.class));
        verifyNoInteractions(notificationPort);
    }

    @Test
    void should_return_account_number_when_success() {
        NationalId nationalId = NationalId.of("1234567890");
        PhoneNumber phoneNumber = PhoneNumber.of("0912345678");
        when(customerRepository.existsByNationalId(nationalId)).thenReturn(false);
        when(kycVerificationPort.verify(nationalId)).thenReturn(KycVerificationResult.pass());
        when(customerRepository.save(any(OnboardingApplication.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        AccountNumber accountNumber = service.processOnboarding(
            nationalId,
            phoneNumber,
            AccountType.SAVINGS
        );

        assertNotNull(accountNumber);
        assertEquals(15, accountNumber.getValue().length());
        assertEquals("004", accountNumber.getValue().substring(0, 3));

        verify(customerRepository).existsByNationalId(nationalId);
        verify(kycVerificationPort).verify(nationalId);
        verify(customerRepository).save(any(OnboardingApplication.class));
        verify(notificationPort).publish(any());
    }
}

// Made with Bob
