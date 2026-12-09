package com.kuleshov.userservice.security;

import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.repository.PaymentCardRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AccessGuard {

    private final PaymentCardRepository cardRepository;

    public AccessGuard(PaymentCardRepository cardRepository) {
        this.cardRepository = cardRepository;
    }

    public AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("No authenticated user in context");
        }
        return user;
    }

    public Long currentUserId() {
        return currentUser().userId();
    }

    public boolean isAdmin() {
        return "ADMIN".equals(currentUser().role());
    }

    public void checkUserAccess(Long userId) {
        AuthenticatedUser current = currentUser();
        if ("ADMIN".equals(current.role())) {
            return;
        }
        if (!current.userId().equals(userId)) {
            throw new AccessDeniedException("You can access only your own resources");
        }
    }

    public void checkCardAccess(Long cardId) {
        if (isAdmin()) {
            return;
        }
        Long ownerId = cardRepository.findOwnerIdByCardId(cardId)
                .orElseThrow(() -> new NotFoundException("Card not found: " + cardId));
        checkUserAccess(ownerId);
    }
}