package com.library.auth.config;

import com.library.auth.entity.Role;
import com.library.auth.entity.User;
import com.library.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        seedUser("Library Admin", "admin@library.com", "Admin@123", Role.ADMIN);
        seedUser("Head Librarian", "librarian@library.com", "Librarian@123", Role.LIBRARIAN);
        seedUser("Alice Johnson", "alice@library.com", "Member@123", Role.MEMBER);
        seedUser("Bob Williams", "bob@library.com", "Member@123", Role.MEMBER);
        seedUser("Charlie Patel", "charlie@library.com", "Member@123", Role.MEMBER);
    }

    private void seedUser(String name, String email, String rawPassword, Role role) {
        if (!userRepository.existsByEmailIgnoreCase(email)) {
            userRepository.save(new User(name, email, passwordEncoder.encode(rawPassword), role, true));
            log.info("Seeded {} user: {}", role, email);
        }
    }
}
