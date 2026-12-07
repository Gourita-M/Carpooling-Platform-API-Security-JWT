package org.carpooling.platform.service.impl;

import org.carpooling.platform.dto.request.RegisterRequestDTO;
import org.carpooling.platform.dto.response.UserResponseDTO;
import org.carpooling.platform.entity.Passenger;
import org.carpooling.platform.entity.User;
import org.carpooling.platform.enums.UserRole;
import org.carpooling.platform.repository.DriverRepository;
import org.carpooling.platform.repository.PassengerRepository;
import org.carpooling.platform.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private PassengerRepository passengerRepository;
    @Mock
    private DriverRepository driverRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void ShouldRegisterUser(){
        RegisterRequestDTO request = new RegisterRequestDTO(
                "Doe",
                "Jane",
                "0612345678",
                "  Jane.Doe@example.com  ",
                "password123",
                UserRole.PASSENGER,
                null
        );

        when(userRepository.existsByEmail("jane.doe@example.com"))
                .thenReturn(false);
        when(passwordEncoder.encode("password123"))
                .thenReturn("hashed-password");
        when(userRepository.save(any(User.class)))
                .thenAnswer(invocation -> {
                    User user = invocation.getArgument(0);
                    user.setId(42L);
                    return user;
                });
        when(passengerRepository.save(any(Passenger.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserResponseDTO result = authService.register(request);

        assertThat(result.id()).isEqualTo(42L);
        assertThat(result.email()).isEqualTo("jane.doe@example.com");
        assertThat(result.role()).isEqualTo(UserRole.PASSENGER);

        verify(userRepository).save(argThat(user ->
                user.getLastName().equals("Doe")
                        && user.getFirstName().equals("Jane")
                        && user.getPhone().equals("0612345678")
                        && user.getEmail().equals("jane.doe@example.com")
                        && user.getPassword().equals("hashed-password")
                        && user.getRole() == UserRole.PASSENGER
        ));
        verify(passengerRepository).save(argThat(passenger ->
                passenger.getUser() != null
                        && passenger.getUser().getId().equals(42L)
        ));
        verifyNoInteractions(driverRepository);
    }
}
