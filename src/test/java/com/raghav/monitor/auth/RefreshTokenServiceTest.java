package com.raghav.monitor.auth;

import com.raghav.monitor.common.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock RefreshTokenRepository refreshTokenRepository;
    @InjectMocks RefreshTokenService refreshTokenService;

    @org.junit.jupiter.api.BeforeEach
    void setup() {
        ReflectionTestUtils.setField(refreshTokenService, "refreshExpirationDays", 7);
    }

    @Test
    void create_savesTokenWithCorrectExpiry() {
        User user = new User();
        user.setId(1L);
        when(refreshTokenRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        RefreshToken token = refreshTokenService.create(user);

        assertThat(token.getUser()).isEqualTo(user);
        assertThat(token.getToken()).isNotBlank();
        assertThat(token.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(6));
        assertThat(token.isRevoked()).isFalse();
    }

    @Test
    void validate_returnsToken_whenValid() {
        RefreshToken token = new RefreshToken();
        token.setToken("valid-token");
        token.setRevoked(false);
        token.setExpiresAt(LocalDateTime.now().plusDays(7));
        when(refreshTokenRepository.findByToken("valid-token")).thenReturn(Optional.of(token));

        RefreshToken result = refreshTokenService.validate("valid-token");

        assertThat(result).isEqualTo(token);
    }

    @Test
    void validate_throwsNotFound_whenTokenMissing() {
        when(refreshTokenRepository.findByToken("bad")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> refreshTokenService.validate("bad"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validate_throwsNotFound_whenTokenRevoked() {
        RefreshToken token = new RefreshToken();
        token.setRevoked(true);
        token.setExpiresAt(LocalDateTime.now().plusDays(7));
        when(refreshTokenRepository.findByToken("revoked")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validate("revoked"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void validate_throwsNotFound_whenTokenExpired() {
        RefreshToken token = new RefreshToken();
        token.setRevoked(false);
        token.setExpiresAt(LocalDateTime.now().minusDays(1));
        when(refreshTokenRepository.findByToken("expired")).thenReturn(Optional.of(token));

        assertThatThrownBy(() -> refreshTokenService.validate("expired"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void revoke_setsRevokedTrue() {
        RefreshToken token = new RefreshToken();
        token.setRevoked(false);
        when(refreshTokenRepository.findByToken("t")).thenReturn(Optional.of(token));
        when(refreshTokenRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        refreshTokenService.revoke("t");

        assertThat(token.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(token);
    }
}
