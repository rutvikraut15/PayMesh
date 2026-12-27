package com.paymesh.security;

import com.paymesh.common.PayMeshException;
import com.paymesh.user.User;
import com.paymesh.user.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class CurrentUserProvider {

    private final UserRepository userRepository;

    public CurrentUserProvider(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<String> getCurrentEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return Optional.empty();
        }
        return Optional.ofNullable(auth.getName());
    }

    public Optional<User> getCurrentUser() {
        return getCurrentEmail().flatMap(userRepository::findByEmailIgnoreCase);
    }

    public User requireCurrentUser() {
        return getCurrentUser().orElseThrow(() -> PayMeshException.unauthorized("Authenticated user not found"));
    }

    public String getCurrentActor() {
        return getCurrentEmail().orElse("SYSTEM");
    }
}
