package com.santi.b2chat.service;

import com.santi.b2chat.dto.user.UserRegisterRequest;
import com.santi.b2chat.dto.user.UserResponse;
import com.santi.b2chat.exception.DuplicateEmailException;
import com.santi.b2chat.model.User;
import com.santi.b2chat.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserService userService;

    @Test
    void register_shouldSaveUserWhenEmailDoesNotExistYet() {
        UserRegisterRequest request = new UserRegisterRequest("santi@correo.com", "Santi", "Calle 123");
        User saved = new User(1L, "santi@correo.com", "Santi", "Calle 123", null);
        when(userRepository.existsByEmail("santi@correo.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(saved);

        UserResponse response = userService.register(request);

        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmail()).isEqualTo("santi@correo.com");
    }

    @Test
    void register_shouldThrowDuplicateEmailExceptionWhenEmailAlreadyExists() {
        UserRegisterRequest request = new UserRegisterRequest("santi@correo.com", "Santi", "Calle 123");
        when(userRepository.existsByEmail("santi@correo.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(request))
                .isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void getUserById_shouldReturnUserWhenExists() {
        User user = new User(1L, "santi@correo.com", "Santi", "Calle 123", null);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        UserResponse response = userService.getUserById(1L);

        assertThat(response.getEmail()).isEqualTo("santi@correo.com");
    }
}
