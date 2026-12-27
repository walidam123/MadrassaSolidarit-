package com.madrassa.auth.config;

import com.madrassa.auth.entity.User;
import com.madrassa.auth.repository.UserRepository;
import com.madrassa.common.enums.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Cree les comptes internes initiaux (ADMIN et LOGISTICS) en dev s'ils n'existent pas. */
@Component
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true", matchIfMissing = true)
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String logisticsEmail;
    private final String logisticsPassword;

    public AdminBootstrap(UserRepository userRepository, PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap-admin.email}") String adminEmail,
                          @Value("${app.bootstrap-admin.password}") String adminPassword,
                          @Value("${app.bootstrap-logistics.email:logistics@madrassa.ma}") String logisticsEmail,
                          @Value("${app.bootstrap-logistics.password:Logistics@12345}") String logisticsPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.logisticsEmail = logisticsEmail;
        this.logisticsPassword = logisticsPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        seedAccount(adminEmail, adminPassword, "Admin", "Madrassa", Role.ADMIN);
        seedAccount(logisticsEmail, logisticsPassword, "Responsable", "Logistique", Role.LOGISTICS);
    }

    private void seedAccount(String email, String rawPassword, String firstName, String lastName, Role role) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User user = new User();
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email.toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        userRepository.save(user);
        log.info("Compte {} initial cree : {}", role, email);
    }
}
