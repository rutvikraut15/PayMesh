package com.paymesh.user;

import com.paymesh.audit.AuditService;
import com.paymesh.auth.AuthService;
import com.paymesh.common.PayMeshException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Role-based user administration")
public class UserController {

    public record UpdateRoleRequest(@NotNull Role role) {}

    private final UserRepository userRepository;
    private final AuditService auditService;

    public UserController(UserRepository userRepository, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthService.UserProfileDto> list() {
        return userRepository.findAll().stream().map(AuthService.UserProfileDto::from).toList();
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthService.UserProfileDto updateRole(@PathVariable UUID id, @Valid @RequestBody UpdateRoleRequest req) {
        User user = userRepository.findById(id).orElseThrow(() -> PayMeshException.notFound("User not found"));
        Role previous = user.getRole();
        user.setRole(req.role());
        user = userRepository.save(user);
        auditService.record("USER_ROLE_UPDATED", "USER", user.getId().toString(),
                "Changed role for " + user.getEmail() + " from " + previous + " to " + req.role(), "WARN");
        return AuthService.UserProfileDto.from(user);
    }
}
