package com.ansar.simplechatapp.service;

import com.ansar.simplechatapp.model.User;
import com.ansar.simplechatapp.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    /**
     * Find a user by their email (used as username in Spring Security / JWT)
     */
    public User findByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    /**
     * Find a user by ID
     */
    public User findById(Long id) {
        return userRepository.findById(id).orElse(null);
    }

    /**
     * Get all users (optional, useful for listing available chat users)
     */
    public List<User> findAll() {
        return userRepository.findAll();
    }

    /**
     * Save a new user
     */
    public User save(User user) {
        return userRepository.save(user);
    }
}
