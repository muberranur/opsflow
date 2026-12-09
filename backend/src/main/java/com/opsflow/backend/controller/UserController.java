package com.opsflow.backend.controller;

import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.dto.UpdateUserRequest;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// Yetkiler SecurityConfig'de: listeleme Admin/Operator, değişiklik yalnızca Admin
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(userService.getAllUsers());
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUser(id));
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(
            @Valid @RequestBody CreateUserRequest request,
            CurrentUser currentUser) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(userService.createUser(request, currentUser));
    }

    // Kullanıcılar silinmez, pasife alınır (enabled=false); geçmiş kayıtlar korunur
    @PatchMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            CurrentUser currentUser) {
        return ResponseEntity.ok(userService.updateUser(id, request, currentUser));
    }
}
