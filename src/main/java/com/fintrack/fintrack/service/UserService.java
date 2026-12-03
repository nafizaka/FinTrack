package com.fintrack.fintrack.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.fintrack.dto.RegistrationForm;
import com.fintrack.fintrack.model.User;
import com.fintrack.fintrack.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User register(RegistrationForm form) {

        User user = new User();

        user.setName(form.getName().trim());
        user.setEmail(form.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(form.getPassword()));

        return userRepository.save(user);
    }

    @Transactional
    public User updateProfile(Long userId, String name, String email) {

        User user = userRepository.findById(userId)
                .orElseThrow(()
                        -> new IllegalArgumentException("Pengguna tidak ditemukan"));

        String normalizedEmail = email.trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)
                && !user.getEmail().equalsIgnoreCase(normalizedEmail)) {
            throw new IllegalArgumentException(
                    "Email sudah digunakan oleh akun lain."
            );
        }

        user.setName(name.trim());
        user.setEmail(normalizedEmail);

        return userRepository.save(user);
    }
}
