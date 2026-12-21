package com.kuleshov.userservice.controller;

import com.kuleshov.userservice.dto.PageResponse;
import com.kuleshov.userservice.dto.UserRequest;
import com.kuleshov.userservice.dto.UserResponse;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.mapper.UserMapper;
import com.kuleshov.userservice.security.AccessGuard;
import com.kuleshov.userservice.service.UserService;
import com.kuleshov.userservice.specification.UserSpecifications;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final UserMapper userMapper;
    private final AccessGuard accessGuard;

    public UserController(UserService userService,
                          UserMapper userMapper,
                          AccessGuard accessGuard) {
        this.userService = userService;
        this.userMapper = userMapper;
        this.accessGuard = accessGuard;
    }

    @PostMapping
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody UserRequest request) {
        User entity = userMapper.toEntity(request);
        User created = userService.createUser(entity);
        UserResponse response = userMapper.toResponse(created);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(@PathVariable Long id) {

        accessGuard.checkUserAccess(id);

        UserResponse response = userService.getByIdAsResponse(id);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> getAllUsers(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String surname,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) LocalDate birthDateFrom,
            @RequestParam(required = false) LocalDate birthDateTo,
            Pageable pageable) {

        Specification<User> spec = UserSpecifications.buildFilter(
                name, surname, active, birthDateFrom, birthDateTo);

        Page<UserResponse> dtoPage = userService.getAllAsResponses(spec, pageable);
        return ResponseEntity.ok(PageResponse.from(dtoPage));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(@PathVariable Long id,
                                                   @Valid @RequestBody UserRequest request) {
        accessGuard.checkUserAccess(id);

        User existing = userService.getById(id);
        userMapper.updateEntity(request, existing);
        User updated = userService.updateUser(id, existing);
        UserResponse response = userMapper.toResponse(updated);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/activate")
    public ResponseEntity<UserResponse> activateUser(@PathVariable Long id) {
        User user = userService.activate(id);
        UserResponse response = userMapper.toResponse(user);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<UserResponse> deactivateUser(@PathVariable Long id) {
        User user = userService.deactivate(id);
        UserResponse response = userMapper.toResponse(user);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/by-email")
    public ResponseEntity<UserResponse> getUserByEmail(@RequestParam String email) {
        accessGuard.checkEmailAccess(email);
        return ResponseEntity.ok(userService.getUserByEmail(email));
    }
}