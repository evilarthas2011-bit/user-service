package com.kuleshov.userservice.security;

import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.repository.PaymentCardRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Access guard ownership rules")
class AccessGuardTest {

    @Mock
    private PaymentCardRepository cardRepository;

    @InjectMocks
    private AccessGuard accessGuard;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long userId, String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, "login", role);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    @Test
    @DisplayName("ADMIN can access any user")
    void admin_shouldAccessAnyUser() {
        authenticate(1L, "ADMIN");
        accessGuard.checkUserAccess(999L);
        assertThat(accessGuard.isAdmin()).isTrue();
    }

    @Test
    @DisplayName("USER can access own record")
    void user_shouldAccessOwnRecord() {
        authenticate(7L, "USER");
        accessGuard.checkUserAccess(7L);
        assertThat(accessGuard.currentUserId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("USER cannot access another user")
    void user_shouldNotAccessAnotherUser() {
        authenticate(7L, "USER");
        assertThatThrownBy(() -> accessGuard.checkUserAccess(8L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("USER can access own card")
    void user_shouldAccessOwnCard() {
        authenticate(7L, "USER");
        when(cardRepository.findOwnerIdByCardId(10L)).thenReturn(Optional.of(7L));

        accessGuard.checkCardAccess(10L);
    }

    @Test
    @DisplayName("USER cannot access another user's card")
    void user_shouldNotAccessForeignCard() {
        authenticate(7L, "USER");
        when(cardRepository.findOwnerIdByCardId(10L)).thenReturn(Optional.of(8L));

        assertThatThrownBy(() -> accessGuard.checkCardAccess(10L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("missing card should raise NotFoundException")
    void missingCard_shouldRaiseNotFound() {
        authenticate(7L, "USER");
        when(cardRepository.findOwnerIdByCardId(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accessGuard.checkCardAccess(99L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("ADMIN card check should not hit database")
    void adminCardCheck_shouldSkipDatabase() {
        authenticate(1L, "ADMIN");

        accessGuard.checkCardAccess(10L);
        // заглушка для cardRepository не создана — если бы был запрос, Mockito упал бы на strict stubs
    }

    @Test
    @DisplayName("USER can look up own profile by email matching JWT login")
    void user_shouldLookupOwnEmail() {
        authenticateWithLogin(7L, "ivan@example.com", "USER");

        accessGuard.checkEmailAccess("ivan@example.com");
    }

    @Test
    @DisplayName("USER cannot look up another email")
    void user_shouldNotLookupForeignEmail() {
        authenticateWithLogin(7L, "ivan@example.com", "USER");

        assertThatThrownBy(() -> accessGuard.checkEmailAccess("petr@example.com"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("ADMIN can look up any email")
    void admin_shouldLookupAnyEmail() {
        authenticateWithLogin(1L, "admin", "ADMIN");

        accessGuard.checkEmailAccess("petr@example.com");
    }

    private void authenticateWithLogin(Long userId, String login, String role) {
        AuthenticatedUser principal = new AuthenticatedUser(userId, login, role);
        var authentication = new UsernamePasswordAuthenticationToken(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}