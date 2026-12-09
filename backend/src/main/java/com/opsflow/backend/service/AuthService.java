package com.opsflow.backend.service;

import com.opsflow.backend.dto.LoginRequest;
import com.opsflow.backend.dto.LoginResponse;
import com.opsflow.backend.dto.UserResponse;
import com.opsflow.backend.entity.User;
import com.opsflow.backend.exception.ApiException;
import com.opsflow.backend.repository.UserRepository;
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

    // Kullanıcı bulunamasa da şifre karşılaştırması yapılır; böylece yanıt süresinden
    // e-postanın kayıtlı olup olmadığı anlaşılamaz.
    private final String dummyHash;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtEncoder jwtEncoder,
                       @Value("${opsflow.jwt.ttl:PT1H}") Duration tokenTtl) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenTtl = tokenTtl;
        this.dummyHash = passwordEncoder.encode("timing-attack-dummy-password");
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {

        Optional<User> found = userRepository.findByEmail(
                UserService.normalizeEmail(request.email()));

        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        User user = found
                .filter(u -> passwordMatches && u.isEnabled())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS));

        return new LoginResponse(
                issueToken(user),
                "Bearer",
                tokenTtl.toSeconds(),
                UserResponse.from(user)
        );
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
