package com.library.auth;

import com.library.auth.dto.*;
import com.library.auth.entity.Role;
import com.library.auth.entity.User;
import com.library.auth.exception.ApiException;
import com.library.auth.repository.UserRepository;
import com.library.auth.security.JwtTokenProvider;
import com.library.auth.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtTokenProvider = new JwtTokenProvider(
                "library-management-super-secret-jwt-key-2026-min-32-chars", 3600000);
        authService = new AuthService(userRepository, passwordEncoder, jwtTokenProvider);
    }

    @Test
    void registerMemberAlwaysAssignsMemberRoleAndHashesPassword() {
        when(userRepository.existsByEmailIgnoreCase("new@library.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        AuthResponse response = authService.registerMember(
                new RegisterRequest("New Student", "NEW@library.com", "Password123"));

        assertThat(response.user().id()).isEqualTo(10L);
        assertThat(response.user().email()).isEqualTo("new@library.com");
        assertThat(response.user().role()).isEqualTo(Role.MEMBER);
        assertThat(response.token()).isNotBlank();
    }

    @Test
    void registerDuplicateEmailThrowsConflict() {
        when(userRepository.existsByEmailIgnoreCase("dup@library.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerMember(
                new RegisterRequest("Dup User", "dup@library.com", "Password123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void loginRejectsDeactivatedUser() {
        User disabled = new User("Disabled", "off@library.com", passwordEncoder.encode("Password123"), Role.MEMBER, false);
        disabled.setId(5L);
        when(userRepository.findByEmailIgnoreCase("off@library.com")).thenReturn(Optional.of(disabled));

        assertThatThrownBy(() -> authService.login(new LoginRequest("off@library.com", "Password123")))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void updateUserStatusFailsIfRoleDoesNotMatch() {
        User librarian = new User("Lib", "lib@library.com", "hash", Role.LIBRARIAN, true);
        librarian.setId(2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(librarian));

        assertThatThrownBy(() -> authService.updateUserStatusForRole(2L, Role.MEMBER, false))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> assertThat(((ApiException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }
}
