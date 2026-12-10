package com.kuleshov.userservice.service;

import com.kuleshov.userservice.dto.UserResponse;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.mapper.UserMapper;
import com.kuleshov.userservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserService unit tests")
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private UserService userService;

    private User testUser;
    private UserResponse testResponse;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Ivan");
        testUser.setSurname("Ivanov");
        testUser.setEmail("ivan@test.com");
        testUser.setBirthDate(LocalDate.of(1990, 5, 15));
        testUser.setActive(true);

        testResponse = new UserResponse(
                1L, "Ivan", "Ivanov",
                LocalDate.of(1990, 5, 15),
                "ivan@test.com", true,
                LocalDateTime.now(), LocalDateTime.now(),
                java.util.List.of()
        );
    }

    @Test
    @DisplayName("createUser: should create user when email is unique")
    void createUser_whenEmailIsUnique_shouldCreateUser() {
        when(userRepository.existsByEmail(anyString())).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        User created = userService.createUser(testUser);

        assertThat(created).isNotNull();
        assertThat(created.getId()).isEqualTo(1L);
        assertThat(created.getEmail()).isEqualTo("ivan@test.com");

        verify(userRepository).existsByEmail("ivan@test.com");
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("createUser: should throw DuplicateResourceException when email exists")
    void createUser_whenEmailExists_shouldThrowException() {
        when(userRepository.existsByEmail("ivan@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(testUser))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("ivan@test.com");

        verify(userRepository).existsByEmail("ivan@test.com");
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("getByIdAsResponse: should return user when found")
    void getByIdAsResponse_whenUserExists_shouldReturnResponse() {
        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userMapper.toResponse(testUser)).thenReturn(testResponse);

        UserResponse result = userService.getByIdAsResponse(1L);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.email()).isEqualTo("ivan@test.com");

        verify(userRepository).findByIdWithCards(1L);
        verify(userMapper).toResponse(testUser);
    }

    @Test
    @DisplayName("getByIdAsResponse: should throw NotFoundException when user not found")
    void getByIdAsResponse_whenUserNotFound_shouldThrowException() {
        when(userRepository.findByIdWithCards(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getByIdAsResponse(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999");

        verify(userRepository).findByIdWithCards(999L);
        verify(userMapper, never()).toResponse(any());
    }

    @Test
    @DisplayName("updateUser: should update user when email unchanged")
    void updateUser_whenUserExists_shouldUpdateAndReturn() {
        User updatedData = new User();
        updatedData.setName("Ivan");
        updatedData.setSurname("Petrov");
        updatedData.setEmail("ivan@test.com");
        updatedData.setBirthDate(LocalDate.of(1990, 5, 15));

        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = userService.updateUser(1L, updatedData);

        assertThat(result.getSurname()).isEqualTo("Petrov");

        verify(userRepository).findByIdWithCards(1L);
        verify(userRepository).save(any(User.class));
        verify(userRepository, never()).existsByEmail(anyString());
    }

    @Test
    @DisplayName("activate: should set active to true")
    void activate_shouldSetActiveTrue() {
        testUser.setActive(false);
        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.activate(1L);

        assertThat(testUser.getActive()).isTrue();
        verify(userRepository).findByIdWithCards(1L);
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("deactivate: should set active to false")
    void deactivate_shouldSetActiveFalse() {
        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.deactivate(1L);

        assertThat(testUser.getActive()).isFalse();
        verify(userRepository).findByIdWithCards(1L);
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("deleteById: should delete user when exists")
    void deleteById_whenUserExists_shouldDelete() {
        when(userRepository.existsById(1L)).thenReturn(true);
        doNothing().when(userRepository).deleteById(1L);

        userService.deleteById(1L);

        verify(userRepository).existsById(1L);
        verify(userRepository).deleteById(1L);
    }

    @Test
    @DisplayName("deleteById: should throw NotFoundException when user not found")
    void deleteById_whenUserNotFound_shouldThrowException() {
        when(userRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> userService.deleteById(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999");

        verify(userRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("updateUser: should check uniqueness when email changes")
    void updateUser_whenEmailChanges_shouldCheckUniqueness() {
        User updatedData = new User();
        updatedData.setName("Ivan");
        updatedData.setSurname("Ivanov");
        updatedData.setEmail("new@test.com");
        updatedData.setBirthDate(LocalDate.of(1990, 5, 15));

        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User result = userService.updateUser(1L, updatedData);

        assertThat(result.getEmail()).isEqualTo("new@test.com");
        verify(userRepository).existsByEmail("new@test.com");
    }

    @Test
    @DisplayName("updateUser: should throw when new email already taken")
    void updateUser_whenNewEmailTaken_shouldThrowException() {
        User updatedData = new User();
        updatedData.setName("Ivan");
        updatedData.setSurname("Ivanov");
        updatedData.setEmail("taken@test.com");

        when(userRepository.findByIdWithCards(1L)).thenReturn(Optional.of(testUser));
        when(userRepository.existsByEmail("taken@test.com")).thenReturn(true);

        assertThatThrownBy(() -> userService.updateUser(1L, updatedData))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("taken@test.com");

        verify(userRepository, never()).save(any());
    }
}