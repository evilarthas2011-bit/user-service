package com.kuleshov.userservice.repository;

import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.specification.CardSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PaymentCardRepository integration tests with PostgreSQL")
class PaymentCardRepositoryTest extends AbstractRepositoryTest {

    @Autowired
    private PaymentCardRepository cardRepository;

    @Autowired
    private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {
        cardRepository.deleteAll();
        userRepository.deleteAll();

        User u = new User();
        u.setName("Ivan");
        u.setSurname("Ivanov");
        u.setEmail("ivan@test.com");
        u.setBirthDate(LocalDate.of(1990, 5, 15));
        u.setActive(true);
        user = userRepository.saveAndFlush(u);
    }

    private PaymentCard newCard(String number, boolean active) {
        PaymentCard card = new PaymentCard();
        card.setNumber(number);
        card.setHolder("IVAN IVANOV");
        card.setExpirationDate("12/2028");
        card.setActive(active);
        user.addCard(card);
        return card;
    }

    @Test
    @DisplayName("countByUserId: should count cards of given user")
    void countByUserId_shouldWork() {
        newCard("1111222233334444", true);
        newCard("2222333344445555", true);
        userRepository.saveAndFlush(user);

        assertThat(cardRepository.countByUserId(user.getId())).isEqualTo(2);
    }

    @Test
    @DisplayName("findByUserId: should return only cards of that user")
    void findByUserId_shouldReturnCards() {
        newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);

        List<PaymentCard> cards = cardRepository.findByUserId(user.getId());

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).getNumber()).isEqualTo("1111222233334444");
    }

    @Test
    @DisplayName("findByUserId: should support pagination")
    void findByUserId_shouldPaginate() {
        newCard("1111222233334444", true);
        newCard("2222333344445555", true);
        newCard("3333444455556666", true);
        userRepository.saveAndFlush(user);

        var page = cardRepository.findByUserId(user.getId(), PageRequest.of(0, 2));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    @DisplayName("findByNumber: should find card by exact number")
    void findByNumber_shouldWork() {
        newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);

        assertThat(cardRepository.findByNumber("1111222233334444")).isPresent();
        assertThat(cardRepository.findByNumber("0000000000000000")).isEmpty();
    }

    @Test
    @DisplayName("unique constraint: should reject duplicate card number")
    void save_whenDuplicateNumber_shouldThrow() {
        newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);

        PaymentCard duplicate = new PaymentCard();
        duplicate.setNumber("1111222233334444");
        duplicate.setHolder("OTHER");
        duplicate.setExpirationDate("01/2030");
        duplicate.setActive(true);
        duplicate.setUser(user);

        assertThatThrownBy(() -> cardRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("existsByNumberExcludingId: native query should exclude own id")
    void existsByNumberExcludingId_shouldWork() {
        PaymentCard card = newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);
        Long cardId = card.getId();

        assertThat(cardRepository.existsByNumberExcludingId("1111222233334444", cardId)).isFalse();
        assertThat(cardRepository.existsByNumberExcludingId("1111222233334444", 999999L)).isTrue();
        assertThat(cardRepository.existsByNumberExcludingId("0000000000000000", 999999L)).isFalse();
    }

    @Test
    @DisplayName("findActiveCardsWithUser: JOIN FETCH should return only active with user loaded")
    void findActiveCardsWithUser_shouldWork() {
        newCard("1111222233334444", true);
        newCard("2222333344445555", false);
        userRepository.saveAndFlush(user);

        List<PaymentCard> cards = cardRepository.findActiveCardsWithUser(user.getId());

        assertThat(cards).hasSize(1);
        assertThat(cards.get(0).getNumber()).isEqualTo("1111222233334444");
        assertThat(cards.get(0).getUser().getEmail()).isEqualTo("ivan@test.com");
    }

    @Test
    @DisplayName("findByUserIdAndActiveTrue: named method should filter by active")
    void findByUserIdAndActiveTrue_shouldWork() {
        newCard("1111222233334444", true);
        newCard("2222333344445555", false);
        userRepository.saveAndFlush(user);

        assertThat(cardRepository.findByUserIdAndActiveTrue(user.getId())).hasSize(1);
    }

    @Test
    @DisplayName("foreign key: should reject card for non-existent user")
    void save_whenUserNotExists_shouldThrow() {
        User ghost = new User();
        ghost.setId(999999L);

        PaymentCard orphan = new PaymentCard();
        orphan.setNumber("1111222233334444");
        orphan.setHolder("GHOST");
        orphan.setExpirationDate("12/2028");
        orphan.setActive(true);
        orphan.setUser(ghost);

        assertThatThrownBy(() -> cardRepository.saveAndFlush(orphan))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("Specification: should filter cards by user name")
    void specification_shouldFilterByUserName() {
        newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);

        Specification<PaymentCard> spec = CardSpecifications.buildFilter("iva", null, null);
        Page<PaymentCard> page = cardRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getNumber()).isEqualTo("1111222233334444");
    }

    @Test
    @DisplayName("Specification: should return empty when no match")
    void specification_whenNoMatch_shouldReturnEmpty() {
        newCard("1111222233334444", true);
        userRepository.saveAndFlush(user);

        Specification<PaymentCard> spec = CardSpecifications.buildFilter("nonexistent", null, null);

        assertThat(cardRepository.findAll(spec, PageRequest.of(0, 10)).getContent()).isEmpty();
    }
}