package com.kuleshov.userservice.service;

import com.kuleshov.userservice.dto.UserResponse;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.mapper.UserMapper;
import com.kuleshov.userservice.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private final UserRepository userRepository;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.userMapper = userMapper;
    }

    @Transactional
    public User createUser(User user) {
        if (userRepository.existsByEmail(user.getEmail())) {
            throw new DuplicateResourceException("User with email " + user.getEmail() + " already exists");
        }
        User saved = userRepository.save(user);
        log.info("Created user id={}, email={}", saved.getId(), saved.getEmail());
        return saved;
    }

    public User getById(Long id) {
        return userRepository.findByIdWithCards(id)
                .orElseThrow(() -> new NotFoundException("User not found with id: " + id));
    }

    @Cacheable(value = "users", key = "#id")
    public UserResponse getByIdAsResponse(Long id) {
        User user = getById(id);
        return userMapper.toResponse(user);
    }

    public User getByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User not found with email: " + email));
    }

    public Page<UserResponse> getAllAsResponses(Specification<User> spec, Pageable pageable) {
        Page<User> page = userRepository.findAll(spec, pageable);
        return page.map(userMapper::toResponse);
    }

    public Page<User> getAll(Specification<User> spec, Pageable pageable) {
        return userRepository.findAll(spec, pageable);
    }

    public Page<User> getAllActive(Pageable pageable) {
        return userRepository.findByActiveTrue(pageable);
    }

    public List<User> findByNameContaining(String name) {
        return userRepository.findByNameContainingIgnoreCase(name);
    }

    public long countActive() {
        return userRepository.countActiveUsers();
    }

    @CacheEvict(value = "users", key = "#id")
    @Transactional
    public User updateUser(Long id, User updatedUser) {
        User existing = getById(id);
        if (!existing.getEmail().equals(updatedUser.getEmail())
                && userRepository.existsByEmail(updatedUser.getEmail())) {
            throw new DuplicateResourceException("Email " + updatedUser.getEmail() + " is already taken");
        }
        existing.setName(updatedUser.getName());
        existing.setSurname(updatedUser.getSurname());
        existing.setEmail(updatedUser.getEmail());
        existing.setBirthDate(updatedUser.getBirthDate());
        User saved = userRepository.save(existing);
        log.info("Updated user id={}", saved.getId());
        return saved;
    }

    @CachePut(value = "users", key = "#id")
    @Transactional
    public User activate(Long id) {
        User user = getById(id);
        user.setActive(true);
        log.info("Activated user id={}", id);
        return userRepository.save(user);
    }

    @CachePut(value = "users", key = "#id")
    @Transactional
    public User deactivate(Long id) {
        User user = getById(id);
        user.setActive(false);
        log.info("Deactivated user id={}", id);
        return userRepository.save(user);
    }

    @CacheEvict(value = "users", key = "#id")
    @Transactional
    public void deleteById(Long id) {
        if (!userRepository.existsById(id)) {
            throw new NotFoundException("User not found with id: " + id);
        }
        userRepository.deleteById(id);
        log.info("Deleted user id={}", id);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserByEmail(String email) {
        log.info("Fetching user by email: {}", email);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new NotFoundException("User with email " + email + " not found"));
        return userMapper.toResponse(user);
    }
}