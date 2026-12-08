package com.kuleshov.userservice.service;


import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public User creatUser(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new IllegalArgumentException("User with email " +
                    user.getEmail() + " already exist");
        }

        User saved = userRepository.save(user);
        log.info("Created user with id={}, email={}", saved.getId(), saved.getEmail());
        return saved;
    }

    @Transactional(readOnly = true)
    public User getById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public User getByEmail(String email){
        return userRepository.findByEmail(email)
                .orElseThrow(()-> new RuntimeException("User with email: " + email +" not found"));
    }

    @Transactional(readOnly = true)
    public Page<User> getAll(Specification<User> spec, Pageable pageable) {
        return userRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Page<User> getAllActive(Pageable pageable) {
        return userRepository.findByActiveTrue(pageable);
    }

    @Transactional(readOnly = true)
    public List<User> findByNameContaining(String name) {
        return userRepository.findByNameContainingIgnoreCase(name);
    }


    @Transactional(readOnly = true)
    public long countActive() {
        return userRepository.countActiveUsers();
    }


    @Transactional
    public User updateUser (Long id, User updatedUser) {
        User existing = getById(id);

        if (!existing.getEmail().equals(updatedUser.getEmail())
                && userRepository.existsByEmail(updatedUser.getEmail())) {
            throw new IllegalArgumentException(
                    "Email " + updatedUser.getEmail() + " is already taken"
            );
        }

        existing.setName(updatedUser.getName());
        existing.setSurname(updatedUser.getSurname());
        existing.setEmail(updatedUser.getEmail());
        existing.setBirthDate(updatedUser.getBirthDate());

        User saved = userRepository.save(existing);
        log.info("Updated user with id={}", saved.getId());
        return saved;

    }

    @Transactional
    public User activate(Long id) {
        User user = getById(id);
        user.setActive(true);
        log.info("Activated user id={}", id);
        return userRepository.save(user);
    }

    @Transactional
    public User deactivate(Long id) {
        User user = getById(id);
        user.setActive(false);
        log.info("Deactivated user id={}", id);
        return userRepository.save(user);
    }

    @Transactional
    public void deleteById(Long id) {
        if (!userRepository.existsById(id)) {
            throw new RuntimeException("User not found with id: " + id);
        }
        userRepository.deleteById(id);
        log.info("Deleted user id={}", id);
    }
}
