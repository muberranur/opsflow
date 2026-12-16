package com.opsflow.backend.controller;

import com.opsflow.backend.dto.LoginRequest;
import com.opsflow.backend.dto.LoginResponse;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.security.CurrentUser;
import com.opsflow.backend.service.AuthService;
import com.opsflow.backend.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;

    public AuthController(AuthService authService, UserService userService) {
        this.authService = authService;
        this.userService = userService;
    }

    // Giriş: e-posta + şifre karşılığında erişim token'ı döner.
    // Çıkış istemci tarafında token silinerek yapılır (token'lar kısa ömürlüdür).
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    // Canlı demo: şifresiz demo hesabı girişi (yalnızca DEMO_MODE=true iken)
    @PostMapping("/demo")
    public ResponseEntity<LoginResponse> demoLogin() {
        return ResponseEntity.ok(authService.demoLogin());
    }

    // Oturum açmış kullanıcının bilgileri
    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(CurrentUser currentUser) {
        return ResponseEntity.ok(userService.getUser(currentUser.id()));
    }
}
