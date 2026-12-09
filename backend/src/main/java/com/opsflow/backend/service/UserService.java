package com.opsflow.backend.service;

import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.dto.UpdateUserRequest;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.security.CurrentUser;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private static final String ENTITY_TYPE = "USER";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    // E-postalar büyük/küçük harf duyarsız: her zaman küçük harfle saklanır ve aranır
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll(Sort.by(User::getId))
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return UserResponse.from(findUser(id));
    }

    // actor null ise işlem sistem tarafından yapılıyordur (ör. ilk admin)
    @Transactional
    public UserResponse createUser(CreateUserRequest request, CurrentUser actor) {

        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Bu e-posta ile kayıtlı bir kullanıcı zaten var.");
        }

        User user = new User(
                request.name().trim(),
                email,
                passwordEncoder.encode(request.password()),
                request.role()
        );

        User saved = userRepository.save(user);

        auditService.record(actor, AuditAction.USER_CREATED, ENTITY_TYPE, saved.getId(),
                "email=" + saved.getEmail() + ", role=" + saved.getRole());

        return UserResponse.from(saved);
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request, CurrentUser actor) {

        User user = findUser(id);

        ensureNotRemovingLastAdmin(user, request);

        // Şifrenin kendisi asla audit kaydına yazılmaz; yalnızca değiştiği bilgisi
        List<String> changes = new ArrayList<>();

        if (request.name() != null) {
            user.setName(request.name().trim());
            changes.add("name");
        }
        if (request.role() != null && request.role() != user.getRole()) {
            changes.add("role: " + user.getRole() + " -> " + request.role());
            user.setRole(request.role());
        }
        if (request.enabled() != null && request.enabled() != user.isEnabled()) {
            changes.add("enabled: " + user.isEnabled() + " -> " + request.enabled());
            user.setEnabled(request.enabled());
        }
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
            changes.add("password reset");
        }

        User saved = userRepository.saveAndFlush(user);

        if (!changes.isEmpty()) {
            auditService.record(actor, AuditAction.USER_UPDATED, ENTITY_TYPE, id,
                    String.join(", ", changes));
        }

        return UserResponse.from(saved);
    }

    // Sistemde her zaman en az bir aktif admin kalmalı; yoksa kimse kullanıcıları yönetemez
    private void ensureNotRemovingLastAdmin(User user, UpdateUserRequest request) {

        boolean isActiveAdmin = user.getRole() == Role.ADMIN && user.isEnabled();
        boolean losesAdmin = (request.role() != null && request.role() != Role.ADMIN)
                || Boolean.FALSE.equals(request.enabled());

        if (isActiveAdmin && losesAdmin
                && userRepository.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw ApiException.conflict("Sistemde en az bir aktif admin kalmalıdır.");
        }
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Kullanıcı bulunamadı."));
    }
}
