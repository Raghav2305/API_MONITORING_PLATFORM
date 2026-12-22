package com.raghav.monitor.auth;

import com.raghav.monitor.auth.dto.AuthResponse;
import com.raghav.monitor.auth.dto.ForgotPasswordRequest;
import com.raghav.monitor.auth.dto.LoginRequest;
import com.raghav.monitor.auth.dto.RefreshTokenRequest;
import com.raghav.monitor.auth.dto.ResetPasswordRequest;
import com.raghav.monitor.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "Authentication — login, refresh, logout, password reset")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider jwtTokenProvider;
    private final UserDetailsServiceImpl userDetailsService;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final UserRepository userRepository;

    @PostMapping("/login")
    @Operation(summary = "Login and receive access + refresh tokens")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.username(), request.password())
            );
        } catch (BadCredentialsException ex) {
            return ResponseEntity.status(401)
                    .body(ApiResponse.error("Invalid username or password"));
        }

        UserDetails userDetails = userDetailsService.loadUserByUsername(request.username());
        String accessToken = jwtTokenProvider.generateToken(userDetails);
        String role = userDetails.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");

        User user = userRepository.findByUsername(request.username()).orElseThrow();
        RefreshToken refreshToken = refreshTokenService.create(user);

        return ResponseEntity.ok(ApiResponse.ok(
                new AuthResponse(accessToken, refreshToken.getToken(), request.username(), role, jwtTokenProvider.getExpirationMs())
        ));
    }

    @PostMapping("/refresh")
    @Operation(summary = "Get a new access token using a refresh token")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        RefreshToken refreshToken = refreshTokenService.validate(request.refreshToken());
        User user = refreshToken.getUser();
        UserDetails userDetails = userDetailsService.loadUserByUsername(user.getUsername());
        if (!userDetails.isEnabled()) {
            return ResponseEntity.status(401).body(ApiResponse.error("Account is deactivated"));
        }
        String accessToken = jwtTokenProvider.generateToken(userDetails);
        String role = userDetails.getAuthorities().iterator().next().getAuthority().replace("ROLE_", "");

        return ResponseEntity.ok(ApiResponse.ok(
                new AuthResponse(accessToken, request.refreshToken(), user.getUsername(), role, jwtTokenProvider.getExpirationMs())
        ));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the refresh token")
    public ResponseEntity<ApiResponse<Void>> logout(@Valid @RequestBody RefreshTokenRequest request) {
        refreshTokenService.revoke(request.refreshToken());
        return ResponseEntity.ok(ApiResponse.ok(null, "Logged out successfully"));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request a password reset token (sent via email)")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        userService.forgotPassword(request.username());
        return ResponseEntity.ok(ApiResponse.ok(null, "If the username exists, a reset token has been sent"));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using a token received via email")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        userService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(ApiResponse.ok(null, "Password reset successfully"));
    }
}
