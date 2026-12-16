package com.opsflow.backend.service;

import com.opsflow.backend.config.DemoProperties;
import com.opsflow.backend.dto.LoginRequest;
import com.opsflow.backend.dto.LoginResponse;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.entity.AuditAction;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class AuthService {

    // Hangi bilginin yanlış olduğu söylenmez (e-posta var mı yok mu sızdırılmaz)
    private static final String INVALID_CREDENTIALS = "E-posta veya şifre hatalı.";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenTtl;
    private final AuditService auditService;
    private final DemoProperties demo;

    // Kullanıcı bulunamasa da şifre karşılaştırması yapılır; böylece yanıt süresinden
    // e-postanın kayıtlı olup olmadığı anlaşılamaz.
    private final String dummyHash;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder,
                       @Value("${opsflow.jwt.ttl:PT1H}") Duration tokenTtl,
                       AuditService auditService,
                       DemoProperties demo) {
        this.demo = demo;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenTtl = tokenTtl;
        this.auditService = auditService;
        this.dummyHash = passwordEncoder.encode("timing-attack-dummy-password");
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {

        String email = UserService.normalizeEmail(request.email());
        Optional<User> found = userRepository.findByEmail(email);

        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        if (found.isEmpty() || !passwordMatches || !found.get().isEnabled()) {
            // Hatalı deneme, istek 401 ile sonlansa da kayıt altına alınır (kaba kuvvet tespiti)
            auditService.recordIndependently(null, AuditAction.LOGIN_FAILED, "USER",
                    found.map(User::getId).orElse(null), "email=" + email);
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }

        User user = found.get();
        auditService.record(new CurrentUser(user.getId(), user.getEmail()),
                AuditAction.LOGIN_SUCCEEDED, "USER", user.getId(), null);

        return new LoginResponse(
                issueToken(user),
                "Bearer",
                tokenTtl.toSeconds(),
                UserResponse.from(user)
        );
    }

    /**
     * Canlı demo için şifresiz giriş: yalnızca demo modu açıkken ve yalnızca demo
     * hesabına (OPERATOR) token verir. Demo modu kapalıysa uç nokta yokmuş gibi 404 döner.
     */
    @Transactional
    public LoginResponse demoLogin() {

        if (!demo.enabled()) {
            throw ApiException.notFound("Demo girişi bu ortamda kapalı.");
        }

        User user = userRepository.findByEmail(UserService.normalizeEmail(demo.email()))
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Demo hesabı henüz hazır değil. Lütfen birkaç saniye sonra tekrar deneyin."));

        auditService.record(new CurrentUser(user.getId(), user.getEmail()),
                AuditAction.LOGIN_SUCCEEDED, "USER", user.getId(), "demo");

        return new LoginResponse(issueToken(user), "Bearer", tokenTtl.toSeconds(),
                UserResponse.from(user));
    }

    private String issueToken(User user) {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("opsflow")
                .issuedAt(now)
                .expiresAt(now.plus(tokenTtl))
                .subject(user.getId().toString())
                .claim("email", user.getEmail())
                .claim("name", user.getName())
                .claim("roles", List.of(user.getRole().name()))
                .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
