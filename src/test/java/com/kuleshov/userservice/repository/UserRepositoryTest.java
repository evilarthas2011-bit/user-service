package com.kuleshov.userservice.repository;

import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.specification.UserSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("UserRepository integration tests with PostgreSQL")
class UserRepositoryTest extends AbstractRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PaymentCardRepository cardRepository;

    private User savedUser;

    @BeforeEach
    void setUp() {
        cardRepository.deleteAll();
        userRepository.deleteAll();

        User user = new User();
        user.setName("Ivan");
        user.setSurname("Ivanov");
        user.setEmail("ivan@test.com");
        user.setBirthDate(LocalDate.of(1990, 5, 15));
        user.setActive(true);

        savedUser = userRepository.saveAndFlush(user);
    }

    @Test
    @DisplayName("save: should populate audit fields automatically")
    void save_shouldPopulateAuditFields() {
        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("findByEmail: should return user when email exists")
    void findByEmail_shouldReturnUser() {
        Optional<User> found = userRepository.findByEmail("ivan@test.com");

        assertThat(found).isPresent();
        assertThat(found.get().getSurname()).isEqualTo("Ivanov");
    }

    @Test
    @DisplayName("findByEmail: should return empty when email unknown")
    void findByEmail_whenUnknown_shouldReturnEmpty() {
        assertThat(userRepository.findByEmail("nobody@test.com")).isEmpty();
    }

    @Test
    @DisplayName("existsByEmail: should reflect actual presence")
    void existsByEmail_shouldWork() {
        assertThat(userRepository.existsByEmail("ivan@test.com")).isTrue();
        assertThat(userRepository.existsByEmail("nobody@test.com")).isFalse();
    }

    @Test
    @DisplayName("unique constraint: should reject duplicate email")
    void save_whenDuplicateEmail_shouldThrow() {
        User duplicate = new User();
        duplicate.setName("Petr");
        duplicate.setSurname("Petrov");
        duplicate.setEmail("ivan@test.com");
        duplicate.setActive(true);

        assertThatThrownBy(() -> userRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("findByIdWithCards: should fetch cards in same query")
    void findByIdWithCards_shouldLoadCards() {
        PaymentCard card = new PaymentCard();
        card.setNumber("1234567890123456");
        card.setHolder("IVAN IVANOV");
        card.setExpirationDate("12/2028");
        card.setActive(true);
        savedUser.addCard(card);
        userRepository.saveAndFlush(savedUser);

        Optional<User> found = userRepository.findByIdWithCards(savedUser.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getPaymentCards()).hasSize(1);
        assertThat(found.get().getPaymentCards().get(0).getNumber()).isEqualTo("1234567890123456");
    }

    @Test
    @DisplayName("countActiveUsers: JPQL should count only active")
    void countActiveUsers_shouldCountOnlyActive() {
        User inactive = new User();
        inactive.setName("Petr");
        inactive.setSurname("Petrov");
        inactive.setEmail("petr@test.com");
        inactive.setActive(false);
        userRepository.saveAndFlush(inactive);

        assertThat(userRepository.countActiveUsers()).isEqualTo(1);
    }

    @Test
    @DisplayName("findByNameContainingIgnoreCase: JPQL should ignore case")
    void findByNameContainingIgnoreCase_shouldWork() {
        assertThat(userRepository.findByNameContainingIgnoreCase("IVA")).hasSize(1);
        assertThat(userRepository.findByNameContainingIgnoreCase("xyz")).isEmpty();
    }

    @Test
    @DisplayName("findByActiveTrue: should support pagination")
    void findByActiveTrue_shouldPaginate() {
        for (int i = 0; i < 3; i++) {
            User u = new User();
            u.setName("User" + i);
            u.setSurname("Test");
            u.setEmail("user" + i + "@test.com");
            u.setActive(true);
            userRepository.saveAndFlush(u);
        }

        Page<User> page = userRepository.findByActiveTrue(PageRequest.of(0, 2));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(4);
        assertThat(page.getTotalPages()).isEqualTo(2);
    }

    @Test
    @DisplayName("Specification: should filter by name and surname")
    void specification_shouldFilter() {
        Specification<User> spec = UserSpecifications.buildFilter("iva", "ivano", true, null, null);

        Page<User> page = userRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getEmail()).isEqualTo("ivan@test.com");
    }

    @Test
    @DisplayName("Specification: should return empty when no match")
    void specification_whenNoMatch_shouldReturnEmpty() {
        Specification<User> spec = UserSpecifications.buildFilter("nonexistent", null, null, null, null);

        assertThat(userRepository.findAll(spec, PageRequest.of(0, 10)).getContent()).isEmpty();
    }

    @Test
    @DisplayName("delete: should cascade remove user cards")
    void delete_shouldCascadeCards() {
        PaymentCard card = new PaymentCard();
        card.setNumber("1234567890123456");
        card.setHolder("IVAN IVANOV");
        card.setExpirationDate("12/2028");
        card.setActive(true);
        savedUser.addCard(card);
        userRepository.saveAndFlush(savedUser);

        Long userId = savedUser.getId();
        assertThat(cardRepository.countByUserId(userId)).isEqualTo(1);

        userRepository.deleteById(userId);
        userRepository.flush();

        assertThat(cardRepository.countByUserId(userId)).isZero();
        assertThat(userRepository.findById(userId)).isEmpty();
    }
}