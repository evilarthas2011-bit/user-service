package com.kuleshov.userservice.service;

import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.entity.User;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.LimitExceededException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.repository.PaymentCardRepository;
import com.kuleshov.userservice.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class CardService {

    private static final Logger log = LoggerFactory.getLogger(CardService.class);
    private static final int MAX_CARDS_PER_USER = 5;

    private final PaymentCardRepository cardRepository;
    private final UserRepository userRepository;

    public CardService(PaymentCardRepository cardRepository, UserRepository userRepository) {
        this.cardRepository = cardRepository;
        this.userRepository = userRepository;
    }

    @CacheEvict(value = "users", key = "#userId")
    @Transactional
    public PaymentCard createCard(Long userId, PaymentCard card) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found: " + userId));

        long currentCount = cardRepository.countByUserId(userId);
        if (currentCount >= MAX_CARDS_PER_USER) {
            throw new LimitExceededException(
                    String.format("User %d already has maximum %d cards", userId, MAX_CARDS_PER_USER));
        }

        if (cardRepository.findByNumber(card.getNumber()).isPresent()) {
            throw new DuplicateResourceException(
                    "Card with number " + maskCardNumber(card.getNumber()) + " already exists");
        }

        user.addCard(card);
        PaymentCard saved = cardRepository.save(card);
        userRepository.save(user);
        log.info("Created card id={} for user id={}", saved.getId(), userId);
        return saved;
    }

    public PaymentCard getById(Long id) {
        return cardRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Card not found: " + id));
    }

    public List<PaymentCard> getByUserId(Long userId) {
        return cardRepository.findByUserId(userId);
    }

    public Page<PaymentCard> getByUserId(Long userId, Pageable pageable) {
        return cardRepository.findByUserId(userId, pageable);
    }

    public Page<PaymentCard> getAll(Specification<PaymentCard> spec, Pageable pageable) {
        return cardRepository.findAll(spec, pageable);
    }

    public List<PaymentCard> getActiveByUserId(Long userId) {
        return cardRepository.findByUserIdAndActiveTrue(userId);
    }

    public List<PaymentCard> getActiveCardsWithUser(Long userId) {
        return cardRepository.findActiveCardsWithUser(userId);
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public PaymentCard updateCard(Long id, PaymentCard updatedCard) {
        PaymentCard existing = getById(id);
        if (!existing.getNumber().equals(updatedCard.getNumber())
                && cardRepository.existsByNumberExcludingId(updatedCard.getNumber(), id)) {
            throw new DuplicateResourceException(
                    "Card number " + maskCardNumber(updatedCard.getNumber()) + " is already taken");
        }
        existing.setNumber(updatedCard.getNumber());
        existing.setHolder(updatedCard.getHolder());
        existing.setExpirationDate(updatedCard.getExpirationDate());
        PaymentCard saved = cardRepository.save(existing);
        log.info("Updated card id={}", saved.getId());
        return saved;
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public PaymentCard activate(Long id) {
        PaymentCard card = getById(id);
        card.setActive(true);
        log.info("Activated card id={}", id);
        return cardRepository.save(card);
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public PaymentCard deactivate(Long id) {
        PaymentCard card = getById(id);
        card.setActive(false);
        log.info("Deactivated card id={}", id);
        return cardRepository.save(card);
    }

    @CacheEvict(value = "users", allEntries = true)
    @Transactional
    public void deleteById(Long id) {
        if (!cardRepository.existsById(id)) {
            throw new NotFoundException("Card not found: " + id);
        }
        cardRepository.deleteById(id);
        log.info("Deleted card id={}", id);
    }

    private String maskCardNumber(String number) {
        if (number == null || number.length() < 4) return "****";
        return "**** **** **** " + number.substring(number.length() - 4);
    }


}