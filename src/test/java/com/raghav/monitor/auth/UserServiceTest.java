package com.raghav.monitor.auth;

import com.raghav.monitor.alert.EmailService;
import com.raghav.monitor.auth.dto.ChangePasswordRequest;
import com.raghav.monitor.auth.dto.CreateUserRequest;
import com.raghav.monitor.auth.dto.UserResponse;
import com.raghav.monitor.common.ConflictException;
import com.raghav.monitor.common.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock PasswordResetTokenRepository resetTokenRepository;
    @Mock EmailService emailService;

    @InjectMocks UserService userService;

    @Test
    void create_savesUser_whenUsernameIsUnique() {
        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(passwordEncoder.encode("pass123")).thenReturn("hashed");

        User saved = new User();
        saved.setId(1L);
        saved.setUsername("newuser");
        saved.setRole(Role.VIEWER);
        when(userRepository.save(any())).thenReturn(saved);

        UserResponse response = userService.create(
                new CreateUserRequest("newuser", "pass123", Role.VIEWER, "newuser@test.com"));

        assertThat(response.username()).isEqualTo("newuser");
        verify(userRepository).save(any());
    }

    @Test
    void create_throwsConflict_whenUsernameExists() {
        when(userRepository.existsByUsername("existing")).thenReturn(true);

        assertThatThrownBy(() -> userService.create(
                new CreateUserRequest("existing", "pass123", Role.VIEWER, null)))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void deactivate_setsActiveFalse() {
        User user = new User();
        user.setId(1L);
        user.setActive(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(userRepository.save(any())).thenReturn(user);

        userService.deactivate(1L);

        assertThat(user.isActive()).isFalse();
        verify(userRepository).save(user);
    }

    @Test
    void deactivate_throwsNotFound_whenUserMissing() {
        when(userRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.deactivate(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void changePassword_updatesHash_whenCurrentPasswordCorrect() {
        User user = new User();
        user.setUsername("admin");
        user.setPasswordHash("oldHash");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("oldpass", "oldHash")).thenReturn(true);
        when(passwordEncoder.encode("newpass")).thenReturn("newHash");
        when(userRepository.save(any())).thenReturn(user);

        userService.changePassword("admin", new ChangePasswordRequest("oldpass", "newpass"));

        assertThat(user.getPasswordHash()).isEqualTo("newHash");
    }

    @Test
    void changePassword_throwsBadCredentials_whenCurrentPasswordWrong() {
        User user = new User();
        user.setUsername("admin");
        user.setPasswordHash("oldHash");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrongpass", "oldHash")).thenReturn(false);

        assertThatThrownBy(() -> userService.changePassword("admin",
                new ChangePasswordRequest("wrongpass", "newpass")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void forgotPassword_sendsEmail_whenUserExists() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        user.setEmail("admin@test.com");
        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(user));
        when(resetTokenRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        userService.forgotPassword("admin");

        verify(resetTokenRepository).save(any());
        verify(emailService).sendAlert(eq("admin@test.com"), any(), any());
    }

    @Test
    void forgotPassword_doesNothing_whenUserMissing() {
        when(userRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        userService.forgotPassword("ghost");

        verifyNoInteractions(emailService);
        verifyNoInteractions(resetTokenRepository);
    }

    @Test
    void listAll_returnsAllUsers() {
        User u1 = new User(); u1.setId(1L); u1.setUsername("admin"); u1.setRole(Role.ADMIN);
        User u2 = new User(); u2.setId(2L); u2.setUsername("viewer"); u2.setRole(Role.VIEWER);
        when(userRepository.findAllByOrderByIdAsc()).thenReturn(List.of(u1, u2));

        List<UserResponse> result = userService.listAll();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(UserResponse::username).containsExactly("admin", "viewer");
    }
}
