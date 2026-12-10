package com.kuleshov.userservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kuleshov.userservice.dto.PaymentCardRequest;
import com.kuleshov.userservice.dto.PaymentCardResponse;
import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.exception.DuplicateResourceException;
import com.kuleshov.userservice.exception.LimitExceededException;
import com.kuleshov.userservice.exception.NotFoundException;
import com.kuleshov.userservice.mapper.PaymentCardMapper;
import com.kuleshov.userservice.security.AccessGuard;
import com.kuleshov.userservice.security.JwtAuthenticationFilter;
import com.kuleshov.userservice.service.CardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;



@WebMvcTest(
        controllers = PaymentCardController.class,
        properties = {
                "spring.cache.type=none",
                "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
        },
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = JwtAuthenticationFilter.class
        )
)
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("PaymentCardController web layer tests")
class PaymentCardControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CardService cardService;

    @MockitoBean
    private PaymentCardMapper cardMapper;

    @MockitoBean
    private AccessGuard accessGuard;

    private PaymentCard testCard;
    private PaymentCardResponse maskedResponse;
    private PaymentCardRequest validRequest;

    @BeforeEach
    void setUp() {
        testCard = new PaymentCard();
        testCard.setId(10L);
        testCard.setNumber("1234567890123456");
        testCard.setHolder("IVAN IVANOV");
        testCard.setExpirationDate("12/2028");
        testCard.setActive(true);

        maskedResponse = new PaymentCardResponse(
                10L,
                "**** **** **** 3456",
                "IVAN IVANOV",
                "12/2028",
                true,
                LocalDateTime.of(2026, 12, 8, 10, 0),
                LocalDateTime.of(2026, 12, 8, 10, 0)
        );

        validRequest = new PaymentCardRequest("1234567890123456", "IVAN IVANOV", "12/2028");
    }

    @Test
    @DisplayName("POST card: should return 201 with masked number")
    void createCard_shouldReturn201WithMaskedNumber() throws Exception {
        when(cardMapper.toEntity(any(PaymentCardRequest.class))).thenReturn(testCard);
        when(cardService.createCard(eq(1L), any(PaymentCard.class))).thenReturn(testCard);
        when(cardMapper.toResponse(any(PaymentCard.class))).thenReturn(maskedResponse);

        mockMvc.perform(post("/api/v1/cards/users/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.number").value("**** **** **** 3456"))
                .andExpect(jsonPath("$.holder").value("IVAN IVANOV"));
    }

    @Test
    @DisplayName("POST card: should return 400 when expiration month invalid")
    void createCard_whenInvalidExpiration_shouldReturn400() throws Exception {
        String body = """
                {
                  "number": "1234567890123456",
                  "holder": "IVAN IVANOV",
                  "expirationDate": "13/2028"
                }
                """;

        mockMvc.perform(post("/api/v1/cards/users/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("MM/yyyy")));
    }

    @Test
    @DisplayName("POST card: should return 400 when number too short")
    void createCard_whenNumberTooShort_shouldReturn400() throws Exception {
        String body = """
                {
                  "number": "123",
                  "holder": "IVAN IVANOV",
                  "expirationDate": "12/2028"
                }
                """;

        mockMvc.perform(post("/api/v1/cards/users/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("between 16 and 19")));
    }

    @Test
    @DisplayName("POST card: should return 409 when card limit exceeded")
    void createCard_whenLimitExceeded_shouldReturn409() throws Exception {
        when(cardMapper.toEntity(any(PaymentCardRequest.class))).thenReturn(testCard);
        when(cardService.createCard(eq(1L), any(PaymentCard.class)))
                .thenThrow(new LimitExceededException("User 1 already has maximum 5 cards"));

        mockMvc.perform(post("/api/v1/cards/users/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(containsString("maximum 5 cards")));
    }

    @Test
    @DisplayName("POST card: should return 409 when number already exists")
    void createCard_whenDuplicateNumber_shouldReturn409() throws Exception {
        when(cardMapper.toEntity(any(PaymentCardRequest.class))).thenReturn(testCard);
        when(cardService.createCard(eq(1L), any(PaymentCard.class)))
                .thenThrow(new DuplicateResourceException("Card with number **** **** **** 3456 already exists"));

        mockMvc.perform(post("/api/v1/cards/users/1/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("already exists")));
    }

    @Test
    @DisplayName("POST card: should return 404 when user not found")
    void createCard_whenUserNotFound_shouldReturn404() throws Exception {
        when(cardMapper.toEntity(any(PaymentCardRequest.class))).thenReturn(testCard);
        when(cardService.createCard(eq(999L), any(PaymentCard.class)))
                .thenThrow(new NotFoundException("User not found: 999"));

        mockMvc.perform(post("/api/v1/cards/users/999/cards")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validRequest)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(containsString("999")));
    }

    @Test
    @DisplayName("GET card by id: should return 200 with masked number")
    void getCard_shouldReturn200() throws Exception {
        when(cardService.getById(10L)).thenReturn(testCard);
        when(cardMapper.toResponse(any(PaymentCard.class))).thenReturn(maskedResponse);

        mockMvc.perform(get("/api/v1/cards/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.number").value("**** **** **** 3456"));
    }

    @Test
    @DisplayName("GET card by id: should return 404 when not found")
    void getCard_whenNotFound_shouldReturn404() throws Exception {
        when(cardService.getById(999L))
                .thenThrow(new NotFoundException("Card not found: 999"));

        mockMvc.perform(get("/api/v1/cards/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("GET cards by user: should return 200 with pagination")
    void getCardsByUser_shouldReturn200WithPage() throws Exception {
        Page<PaymentCard> page = new PageImpl<>(List.of(testCard), Pageable.ofSize(10), 1);
        when(cardService.getByUserId(eq(1L), any(Pageable.class))).thenReturn(page);
        when(cardMapper.toResponse(any(PaymentCard.class))).thenReturn(maskedResponse);

        mockMvc.perform(get("/api/v1/cards/users/1/cards")
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].number").value("**** **** **** 3456"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    @DisplayName("PUT card: should return 200 with updated data")
    void updateCard_shouldReturn200() throws Exception {
        PaymentCardRequest updateRequest =
                new PaymentCardRequest("9999888877776666", "IVAN PETROV", "06/2029");

        PaymentCardResponse updatedResponse = new PaymentCardResponse(
                10L, "**** **** **** 6666", "IVAN PETROV", "06/2029", true,
                LocalDateTime.of(2026, 12, 8, 10, 0),
                LocalDateTime.of(2026, 12, 8, 12, 0)
        );

        when(cardService.getById(10L)).thenReturn(testCard);
        when(cardService.updateCard(eq(10L), any(PaymentCard.class))).thenReturn(testCard);
        when(cardMapper.toResponse(any(PaymentCard.class))).thenReturn(updatedResponse);

        mockMvc.perform(put("/api/v1/cards/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.number").value("**** **** **** 6666"))
                .andExpect(jsonPath("$.holder").value("IVAN PETROV"));
    }

    @Test
    @DisplayName("PATCH activate: should return 200")
    void activateCard_shouldReturn200() throws Exception {
        mockMvc.perform(patch("/api/v1/cards/10/activate"))
                .andExpect(status().isOk());

        verify(cardService).activate(10L);
    }

    @Test
    @DisplayName("PATCH deactivate: should return 200")
    void deactivateCard_shouldReturn200() throws Exception {
        mockMvc.perform(patch("/api/v1/cards/10/deactivate"))
                .andExpect(status().isOk());

        verify(cardService).deactivate(10L);
    }

    @Test
    @DisplayName("DELETE card: should return 204")
    void deleteCard_shouldReturn204() throws Exception {
        mockMvc.perform(delete("/api/v1/cards/10"))
                .andExpect(status().isNoContent());

        verify(cardService).deleteById(10L);
    }

    @Test
    @DisplayName("GET /cards: should return 200 with page")
    void getAllCards_shouldReturn200() throws Exception {
        PaymentCard card = new PaymentCard();
        card.setId(10L);
        Pageable pageable = PageRequest.of(0, 20);

        when(cardService.getAll(any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(card), pageable, 1));
        when(cardMapper.toResponse(card)).thenReturn(maskedResponse);

        mockMvc.perform(get("/api/v1/cards"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }
}