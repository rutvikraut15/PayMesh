package com.paymesh.auth;

import com.paymesh.audit.AuditService;
import com.paymesh.common.PayMeshException;
import com.paymesh.security.CurrentUserProvider;
import com.paymesh.security.JwtService;
import com.paymesh.user.Role;
import com.paymesh.user.User;
import com.paymesh.user.UserRepository;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class AuthService {

    public record UserProfileDto(
            UUID id,
            String fullName,
            String email,
            Role role,
            String jobTitle,
            boolean active,
            Instant lastLoginAt,
            Instant createdAt
    ) {
        public static UserProfileDto from(User u) {
            return new UserProfileDto(
                    u.getId(), u.getFullName(), u.getEmail(), u.getRole(),
                    u.getJobTitle(), u.isActive(), u.getLastLoginAt(), u.getCreatedAt()
            );
        }
    }

    public record AuthResponse(String accessToken, String tokenType, long expiresInMs, UserProfileDto user) {}

    public record RegisterRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @Size(max = 100) String jobTitle
    ) {}

    public record LoginRequest(
            @NotBlank @Email String email,
            @NotBlank String password
    ) {}

    public record ForgotPasswordRequest(@NotBlank @Email String email) {}

    public record ResetPasswordRequest(
            @NotBlank String token,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {}

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 100) String newPassword
    ) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @Size(max = 100) String jobTitle
    ) {}

    public record ForgotPasswordResponse(String message, String simulatedResetToken) {}

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;

    public AuthService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuthenticationManager authenticationManager,
            AuditService auditService,
            CurrentUserProvider currentUserProvider
    ) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.auditService = auditService;
        this.currentUserProvider = currentUserProvider;
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        if (userRepository.existsByEmailIgnoreCase(req.email().trim())) {
            throw PayMeshException.conflict("EMAIL_EXISTS", "An account with this email already exists.");
        }
        User user = new User();
        user.setFullName(req.fullName().trim());
        user.setEmail(req.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole(Role.DEVELOPER);
        user.setJobTitle(req.jobTitle() != null && !req.jobTitle().isBlank() ? req.jobTitle().trim() : "Payment Engineer");
        user.setActive(true);
        user.setLastLoginAt(Instant.now());
        user = userRepository.save(user);

        auditService.recordWithActor(user.getEmail(), user.getRole().name(),
                "USER_REGISTERED", "USER", user.getId().toString(),
                "New workspace user registered: " + user.getEmail(), "INFO");

        return new AuthResponse(
                jwtService.generateToken(user),
                "Bearer",
                jwtService.getExpirationMs(),
                UserProfileDto.from(user)
        );
    }

    @Transactional
    public AuthResponse login(LoginRequest req) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.email().trim().toLowerCase(), req.password())
        );
        User user = userRepository.findByEmailIgnoreCase(req.email().trim())
                .orElseThrow(() -> PayMeshException.unauthorized("Invalid credentials"));
        user.setLastLoginAt(Instant.now());
        user = userRepository.save(user);

        auditService.recordWithActor(user.getEmail(), user.getRole().name(),
                "USER_LOGIN", "USER", user.getId().toString(),
                "User signed in to PayMesh simulation console", "INFO");

        return new AuthResponse(
                jwtService.generateToken(user),
                "Bearer",
                jwtService.getExpirationMs(),
                UserProfileDto.from(user)
        );
    }

    @Transactional(readOnly = true)
    public UserProfileDto me() {
        return UserProfileDto.from(currentUserProvider.requireCurrentUser());
    }

    @Transactional
    public UserProfileDto updateProfile(UpdateProfileRequest req) {
        User user = currentUserProvider.requireCurrentUser();
        user.setFullName(req.fullName().trim());
        user.setJobTitle(req.jobTitle() != null ? req.jobTitle().trim() : null);
        user = userRepository.save(user);
        auditService.record("PROFILE_UPDATED", "USER", user.getId().toString(),
                "Updated profile information for " + user.getEmail(), "INFO");
        return UserProfileDto.from(user);
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req) {
        User user = currentUserProvider.requireCurrentUser();
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw PayMeshException.badRequest("INVALID_PASSWORD", "Current password is incorrect.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        auditService.record("PASSWORD_CHANGED", "USER", user.getId().toString(),
                "Password changed by user", "WARN");
    }

    @Transactional
    public ForgotPasswordResponse forgotPassword(ForgotPasswordRequest req) {
        User user = userRepository.findByEmailIgnoreCase(req.email().trim()).orElse(null);
        if (user == null) {
            return new ForgotPasswordResponse("If an account exists for that email, a reset link has been generated.", null);
        }
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setToken("pm_rst_" + UUID.randomUUID().toString().replace("-", ""));
        resetToken.setExpiresAt(Instant.now().plus(30, ChronoUnit.MINUTES));
        resetToken.setUsed(false);
        tokenRepository.save(resetToken);

        auditService.recordWithActor(user.getEmail(), user.getRole().name(),
                "PASSWORD_RESET_REQUESTED", "USER", user.getId().toString(),
                "Simulated password reset token generated", "WARN");

        // Returned explicitly ONLY because PayMesh runs in local SIMULATION mode without SMTP.
        return new ForgotPasswordResponse(
                "Simulation mode: use the reset token below within 30 minutes.",
                resetToken.getToken()
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest req) {
        PasswordResetToken token = tokenRepository.findByToken(req.token().trim())
                .orElseThrow(() -> PayMeshException.badRequest("INVALID_TOKEN", "Invalid or expired reset token."));
        if (token.isUsed() || token.getExpiresAt().isBefore(Instant.now())) {
            throw PayMeshException.badRequest("EXPIRED_TOKEN", "This reset token has expired or already been used.");
        }
        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        userRepository.save(user);
        token.setUsed(true);
        tokenRepository.save(token);

        auditService.recordWithActor(user.getEmail(), user.getRole().name(),
                "PASSWORD_RESET_COMPLETED", "USER", user.getId().toString(),
                "Password reset completed via simulated token", "WARN");
    }
}
