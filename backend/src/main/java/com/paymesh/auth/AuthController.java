package com.paymesh.auth;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "JWT authentication, registration, and profile management")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthService.AuthResponse> register(@Valid @RequestBody AuthService.RegisterRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(req));
    }

    @PostMapping("/login")
    public AuthService.AuthResponse login(@Valid @RequestBody AuthService.LoginRequest req) {
        return authService.login(req);
    }

    @GetMapping("/me")
    public AuthService.UserProfileDto me() {
        return authService.me();
    }

    @PutMapping("/profile")
    public AuthService.UserProfileDto updateProfile(@Valid @RequestBody AuthService.UpdateProfileRequest req) {
        return authService.updateProfile(req);
    }

    @PostMapping("/change-password")
    public Map<String, String> changePassword(@Valid @RequestBody AuthService.ChangePasswordRequest req) {
        authService.changePassword(req);
        return Map.of("message", "Password updated successfully.");
    }

    @PostMapping("/forgot-password")
    public AuthService.ForgotPasswordResponse forgotPassword(@Valid @RequestBody AuthService.ForgotPasswordRequest req) {
        return authService.forgotPassword(req);
    }

    @PostMapping("/reset-password")
    public Map<String, String> resetPassword(@Valid @RequestBody AuthService.ResetPasswordRequest req) {
        authService.resetPassword(req);
        return Map.of("message", "Password has been reset successfully.");
    }
}
