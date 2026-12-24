package com.travexa.identity.config;

import com.travexa.identity.domain.Role;
import com.travexa.identity.domain.User;
import com.travexa.identity.repo.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

@Configuration
public class AdminSeeder {

    @Bean
    ApplicationRunner seedAdmin(
            UserRepository users,
            PasswordEncoder encoder,
            @Value("${travexa.admin.email:}") String adminEmail,
            @Value("${travexa.admin.password:}") String adminPassword) {

        return args -> {
            if (adminEmail.isBlank() || adminPassword.isBlank()) {
                return;
            }

            String normalizedEmail = adminEmail.trim()
                    .toLowerCase(Locale.ROOT);

            if (users.existsByEmail(normalizedEmail)) {
                return;
            }

            User admin = new User(
                    normalizedEmail,
                    encoder.encode(adminPassword),
                    "Travexa Administrator",
                    Role.ADMIN
            );

            users.save(admin);
        };
    }
}
