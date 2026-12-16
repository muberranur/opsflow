package com.opsflow.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Yetki kuralları (NFR-02: kontrol backend katmanında yapılır):
 * - POST /api/auth/login, GET /api/health: herkese açık (POST /api/auth/demo yalnızca demo modunda)
 * - /api/users: listeleme Admin/Operator, değişiklik yalnızca Admin
 * - Incident silme: yalnızca Admin
 * - SLO tanımları: değişiklik yalnızca Admin
 * - /api/integrations: JWT yerine entegrasyon token'ı (IntegrationTokenVerifier)
 * - Diğer GET istekleri: giriş yapmış herkes (Viewer dahil)
 * - Diğer tüm değiştirme istekleri (POST/PATCH/PUT/DELETE): Admin/Operator
 *   (Viewer hiçbir veriyi değiştiremez; yeni eklenen uç noktalar da varsayılan olarak korunur)
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JsonSecurityErrorHandler errorHandler)
            throws Exception {

        http
                // Token tabanlı, cookie kullanılmayan API: CSRF ve oturum gerekmez
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // Demo girişi: demo modu kapalıysa 404 döner (AuthService)
                        .requestMatchers(HttpMethod.POST, "/api/auth/demo").permitAll()
                        // Herkese açık canlılık kontrolü (hosting platformu ve frontend kullanır)
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll()
                        .requestMatchers("/error").permitAll()

                        // Actuator ayrı (dışarıya kapalı) management portunda çalışır;
                        // Prometheus ve container health check'leri token olmadan erişir
                        .requestMatchers("/actuator/health/**", "/actuator/info",
                                "/actuator/prometheus").permitAll()

                        // Makineden makineye (Alertmanager, yedekleme betiği): token kontrolü
                        // IntegrationTokenVerifier interceptor'ında yapılır
                        .requestMatchers(HttpMethod.POST, "/api/integrations/**").permitAll()

                        .requestMatchers(HttpMethod.GET, "/api/users/**").hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers("/api/users/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.DELETE, "/api/incidents/**").hasRole("ADMIN")

                        .requestMatchers("/api/audit-events/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.POST, "/api/services/*/health-check").hasAnyRole("ADMIN", "OPERATOR")
                        .requestMatchers(HttpMethod.POST, "/api/services").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/services/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/slo/**").authenticated()
                        .requestMatchers("/api/slo/**").hasRole("ADMIN")

                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers("/api/**").hasAnyRole("ADMIN", "OPERATOR")

                        .anyRequest().authenticated()
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(errorHandler)
                        .accessDeniedHandler(errorHandler))
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable());

        return http.build();
    }

    // Token'daki "roles" claim'ini Spring rollerine çevirir: ["ADMIN"] -> ROLE_ADMIN
    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("roles");
        authorities.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    // Şifreler BCrypt ile hash'lenir (hash'in başında {bcrypt} öneki saklanır)
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    // Frontend (React geliştirme sunucusu) için izin verilen kaynaklar
    @Bean
    CorsConfigurationSource corsConfigurationSource(
            @Value("${opsflow.cors.allowed-origins}") List<String> allowedOrigins) {

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
