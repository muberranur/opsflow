package com.opsflow.backend;

import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.service.UserService;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/**
 * Testlerde istekleri belirli bir rolle yapmak için JWT üretir.
 * Token'daki kullanıcı veritabanında gerçekten vardır (audit kaydı ve FK'ler için).
 * ADMIN için ilk admin kullanılır; böylece "son admin" kuralı testleri bozulmaz.
 */
@Component
public class TestAuth {

    public static final String ADMIN_EMAIL = "admin@test.local";
    public static final String ADMIN_PASSWORD = "admin-test-password";

    private static final Map<Role, Long> USER_IDS = new ConcurrentHashMap<>();

    private final UserService userService;
    private final UserRepository userRepository;

    public TestAuth(UserService userService, UserRepository userRepository) {
        this.userService = userService;
        this.userRepository = userRepository;
    }

    public RequestPostProcessor as(Role role) {
        long id = userId(role);
        return jwt()
                .jwt(token -> token.subject(String.valueOf(id)).claim("email", role + "@test.local"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    public RequestPostProcessor admin() {
        return as(Role.ADMIN);
    }

    public RequestPostProcessor operator() {
        return as(Role.OPERATOR);
    }

    public RequestPostProcessor viewer() {
        return as(Role.VIEWER);
    }

    public long userId(Role role) {
        return USER_IDS.computeIfAbsent(role, r -> r == Role.ADMIN
                ? userRepository.findByEmail(ADMIN_EMAIL).orElseThrow().getId()
                : userService.createUser(new CreateUserRequest(
                        "Test " + r, "test-" + r.name().toLowerCase() + "@test.local",
                        "password123", r), null).id());
    }
}
