package com.opsflow.backend;

import com.opsflow.backend.config.DatabaseUrl;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class BackendApplication {

	// Tüm zamanlar UTC'dir: LocalDateTime.now(), veritabanı ve API yanıtları.
	// Uygulama Docker'da (UTC) da Windows'ta (yerel saat) da aynı davranır;
	// arayüz zamanı kullanıcının saat dilimine kendisi çevirir.
	static {
		TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
	}

	public static void main(String[] args) {
		// Neon/Render tarzı tek satırlık DATABASE_URL desteği (DB_URL yoksa)
		DatabaseUrl.applyFromEnvironment();
		SpringApplication.run(BackendApplication.class, args);
	}

}
