package com.opsflow.backend.config;

import com.opsflow.backend.dto.CreateUserRequest;
import com.opsflow.backend.entity.Role;
import com.opsflow.backend.repository.UserRepository;
import com.opsflow.backend.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Sistemde hiç kullanıcı yoksa ADMIN_EMAIL / ADMIN_PASSWORD ortam değişkenleriyle
 * ilk admin kullanıcısını oluşturur. Kullanıcı varsa hiçbir şey yapmaz.
 */
@Component
@Order(1) // DemoDataSeeder'dan önce: demo kullanıcıları "sistemde kullanıcı var" sayılmasın
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final UserService userService;
    private final String email;
    private final String password;

    public AdminBootstrap(UserRepository userRepository,
                          UserService userService,
                          @Value("${opsflow.bootstrap-admin.email:}") String email,
                          @Value("${opsflow.bootstrap-admin.password:}") String password) {
        this.userRepository = userRepository;
        this.userService = userService;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {

        if (userRepository.count() > 0) {
            return;
        }

        if (email.isBlank() || password.isBlank()) {
            log.warn("Sistemde kullanıcı yok ve ADMIN_EMAIL/ADMIN_PASSWORD tanımlı değil; "
                    + "ilk admin oluşturulamadı. Giriş yapılamayacak.");
            return;
        }

        userService.createUser(new CreateUserRequest("Admin", email, password, Role.ADMIN), null);
        log.info("İlk admin kullanıcısı oluşturuldu: {}", UserService.normalizeEmail(email));
    }
}
