package com.opsflow.backend.service;

import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.dto.UpdateUserRequest;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // E-postalar büyük/küçük harf duyarsız: her zaman küçük harfle saklanır ve aranır
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAll(Sort.by("id"))
                .stream()
                .map(UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        return UserResponse.from(findUser(id));
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {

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

        return UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request) {

        User user = findUser(id);

        ensureNotRemovingLastAdmin(user, request);

        if (request.name() != null) {
            user.setName(request.name().trim());
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.enabled() != null) {
            user.setEnabled(request.enabled());
        }
        if (request.password() != null) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }

        return UserResponse.from(userRepository.saveAndFlush(user));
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
