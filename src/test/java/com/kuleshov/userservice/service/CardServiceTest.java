package com.kuleshov.userservice.service;

import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.LimitExceededException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.repository.PaymentCardRepository;
import com.kuleshov.userservice.repository.UserRepository;
import com.kuleshov.userservice.specification.CardSpecifications;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CardService unit tests")
class CardServiceTest {

    @Mock
    private PaymentCardRepository cardRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CardService cardService;

    private User testUser;
    private PaymentCard testCard;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setName("Ivan");
        testUser.setSurname("Ivanov");
        testUser.setEmail("ivan@test.com");
        testUser.setActive(true);

        testCard = new PaymentCard();
        testCard.setId(10L);
        testCard.setNumber("1234567890123456");
        testCard.setHolder("IVAN IVANOV");
        testCard.setExpirationDate("12/2028");
        testCard.setActive(true);
    }

    @Test
    @DisplayName("createCard: should create card when user has no cards")
    void createCard_whenNoCards_shouldCreate() {
        PaymentCard newCard = new PaymentCard();
        newCard.setNumber("1234567890123456");
        newCard.setHolder("IVAN IVANOV");
        newCard.setExpirationDate("12/2028");

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cardRepository.countByUserId(1L)).thenReturn(0L);
        when(cardRepository.findByNumber("1234567890123456")).thenReturn(Optional.empty());
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentCard result = cardService.createCard(1L, newCard);

        assertThat(result).isNotNull();
        assertThat(result.getUser()).isEqualTo(testUser);
        assertThat(testUser.getPaymentCards()).hasSize(1);

        verify(cardRepository).save(newCard);
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("createCard: should create fifth card when user has four")
    void createCard_whenFourCards_shouldCreateFifth() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cardRepository.countByUserId(1L)).thenReturn(4L);
        when(cardRepository.findByNumber(anyString())).thenReturn(Optional.empty());
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        cardService.createCard(1L, testCard);

        verify(cardRepository).save(testCard);
        verify(userRepository).save(testUser);
    }

    @Test
    @DisplayName("createCard: should throw LimitExceededException when user has five cards")
    void createCard_whenFiveCards_shouldThrowLimitExceeded() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cardRepository.countByUserId(1L)).thenReturn(5L);

        assertThatThrownBy(() -> cardService.createCard(1L, testCard))
                .isInstanceOf(LimitExceededException.class)
                .hasMessageContaining("maximum 5 cards");

        verify(cardRepository, never()).findByNumber(anyString());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createCard: should throw NotFoundException when user does not exist")
    void createCard_whenUserNotFound_shouldThrowNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.createCard(999L, testCard))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999");

        verify(cardRepository, never()).countByUserId(anyLong());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("createCard: should throw DuplicateResourceException with masked number")
    void createCard_whenNumberExists_shouldThrowDuplicateWithMaskedNumber() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(cardRepository.countByUserId(1L)).thenReturn(2L);
        when(cardRepository.findByNumber("1234567890123456")).thenReturn(Optional.of(testCard));

        assertThatThrownBy(() -> cardService.createCard(1L, testCard))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("3456")
                .hasMessageNotContaining("1234567890123456");

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("getById: should return card when found")
    void getById_whenCardExists_shouldReturnCard() {
        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));

        PaymentCard result = cardService.getById(10L);

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getNumber()).isEqualTo("1234567890123456");
    }

    @Test
    @DisplayName("getById: should throw NotFoundException when card not found")
    void getById_whenCardNotFound_shouldThrowNotFound() {
        when(cardRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cardService.getById(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999");
    }

    @Test
    @DisplayName("getByUserId: should return list of user cards")
    void getByUserId_shouldReturnCards() {
        when(cardRepository.findByUserId(1L)).thenReturn(List.of(testCard));

        List<PaymentCard> result = cardService.getByUserId(1L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("getByUserId: should return paginated cards")
    void getByUserId_withPageable_shouldReturnPage() {
        Pageable pageable = PageRequest.of(0, 2);
        Page<PaymentCard> page = new PageImpl<>(List.of(testCard), pageable, 1);
        when(cardRepository.findByUserId(1L, pageable)).thenReturn(page);

        Page<PaymentCard> result = cardService.getByUserId(1L, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("updateCard: should update without uniqueness check when number unchanged")
    void updateCard_whenNumberUnchanged_shouldSkipUniquenessCheck() {
        PaymentCard updatedData = new PaymentCard();
        updatedData.setNumber("1234567890123456");
        updatedData.setHolder("IVAN PETROV");
        updatedData.setExpirationDate("06/2029");

        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentCard result = cardService.updateCard(10L, updatedData);

        assertThat(result.getHolder()).isEqualTo("IVAN PETROV");
        assertThat(result.getExpirationDate()).isEqualTo("06/2029");

        verify(cardRepository, never()).existsByNumberExcludingId(anyString(), anyLong());
    }

    @Test
    @DisplayName("updateCard: should update when new number is free")
    void updateCard_whenNewNumberFree_shouldUpdate() {
        PaymentCard updatedData = new PaymentCard();
        updatedData.setNumber("9999888877776666");
        updatedData.setHolder("IVAN IVANOV");
        updatedData.setExpirationDate("12/2028");

        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));
        when(cardRepository.existsByNumberExcludingId("9999888877776666", 10L)).thenReturn(false);
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentCard result = cardService.updateCard(10L, updatedData);

        assertThat(result.getNumber()).isEqualTo("9999888877776666");
        verify(cardRepository).existsByNumberExcludingId("9999888877776666", 10L);
    }

    @Test
    @DisplayName("updateCard: should throw when new number already taken")
    void updateCard_whenNewNumberTaken_shouldThrowDuplicate() {
        PaymentCard updatedData = new PaymentCard();
        updatedData.setNumber("9999888877776666");
        updatedData.setHolder("IVAN IVANOV");
        updatedData.setExpirationDate("12/2028");

        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));
        when(cardRepository.existsByNumberExcludingId("9999888877776666", 10L)).thenReturn(true);

        assertThatThrownBy(() -> cardService.updateCard(10L, updatedData))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("6666");

        verify(cardRepository, never()).save(any());
    }

    @Test
    @DisplayName("activate: should set active to true")
    void activate_shouldSetActiveTrue() {
        testCard.setActive(false);
        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        cardService.activate(10L);

        assertThat(testCard.getActive()).isTrue();
        verify(cardRepository).save(testCard);
    }

    @Test
    @DisplayName("deactivate: should set active to false")
    void deactivate_shouldSetActiveFalse() {
        when(cardRepository.findById(10L)).thenReturn(Optional.of(testCard));
        when(cardRepository.save(any(PaymentCard.class))).thenAnswer(inv -> inv.getArgument(0));

        cardService.deactivate(10L);

        assertThat(testCard.getActive()).isFalse();
        verify(cardRepository).save(testCard);
    }

    @Test
    @DisplayName("deleteById: should delete card when exists")
    void deleteById_whenCardExists_shouldDelete() {
        when(cardRepository.existsById(10L)).thenReturn(true);

        cardService.deleteById(10L);

        verify(cardRepository).deleteById(10L);
    }

    @Test
    @DisplayName("deleteById: should throw NotFoundException when card not found")
    void deleteById_whenCardNotFound_shouldThrowNotFound() {
        when(cardRepository.existsById(999L)).thenReturn(false);

        assertThatThrownBy(() -> cardService.deleteById(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("999");

        verify(cardRepository, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("getAll: should return page of cards")
    void getAll_shouldReturnPage() {
        Specification<PaymentCard> spec = CardSpecifications.buildFilter(null, null, null);
        Pageable pageable = PageRequest.of(0, 20);
        PaymentCard card = new PaymentCard();
        card.setId(10L);

        when(cardRepository.findAll(spec, pageable))
                .thenReturn(new PageImpl<>(List.of(card), pageable, 1));

        Page<PaymentCard> result = cardService.getAll(spec, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(1);
    }
}