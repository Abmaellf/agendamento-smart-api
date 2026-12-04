package com.agendamento.smart.service;

import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PlatformAdminBootstrap implements ApplicationRunner {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${platform.admin.bootstrap.login:}")
    private String login;

    @Value("${platform.admin.bootstrap.password:}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (login == null || login.isBlank() || password == null || password.isBlank()) {
            return;
        }
        User existing = (User) userRepository.findByLogin(login.trim());
        if (existing != null) {
            if (existing.getRole() != UserRole.SUPER_ADMIN_GLOBAL) {
                throw new IllegalStateException("O login de bootstrap já pertence a uma conta de clínica");
            }
            return;
        }
        userRepository.save(User.builder()
                .login(login.trim().toLowerCase(java.util.Locale.ROOT))
                .password(passwordEncoder.encode(password))
                .role(UserRole.SUPER_ADMIN_GLOBAL)
                .active(true)
                .build());
    }
}
