package com.menuplanner.controller;

import com.menuplanner.controller.AuthController.RegisterRequest;
import com.menuplanner.domain.Household;
import com.menuplanner.repository.AppUserRepository;
import com.menuplanner.repository.HouseholdRepository;
import com.menuplanner.security.JwtUtil;
import com.menuplanner.security.LoginAttempts;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private static final RegisterRequest STRANGER =
            new RegisterRequest("Stranger", "stranger@example.com", "Purple7KettleBarn");

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final JwtUtil jwtUtil = mock(JwtUtil.class);
    private final AuthController controller = new AuthController(
            users, households, mock(PasswordEncoder.class), mock(AuthenticationManager.class), jwtUtil,
            new LoginAttempts());

    @Test
    void refusesNewAccountsByDefault() {
        assertThatThrownBy(() -> controller.register(STRANGER))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(users, never()).save(any());
    }

    @Test
    void allowsNewAccountsWhenTurnedOn() {
        ReflectionTestUtils.setField(controller, "allowRegistration", true);
        Household household = new Household();
        household.setName("Struthers");
        when(households.findAll()).thenReturn(List.of(household));
        when(jwtUtil.generateToken("stranger@example.com")).thenReturn("token");

        assertThat(controller.register(STRANGER)).containsEntry("token", "token");
        verify(users).save(any());
    }
}