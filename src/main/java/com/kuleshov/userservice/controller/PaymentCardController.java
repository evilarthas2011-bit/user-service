package com.kuleshov.userservice.controller;

import com.kuleshov.userservice.dto.PageResponse;
import com.kuleshov.userservice.dto.PaymentCardRequest;
import com.kuleshov.userservice.dto.PaymentCardResponse;
import com.kuleshov.userservice.entity.PaymentCard;
import com.kuleshov.userservice.mapper.PaymentCardMapper;
import com.kuleshov.userservice.security.AccessGuard;
import com.kuleshov.userservice.service.CardService;
import com.kuleshov.userservice.specification.CardSpecifications;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cards")
public class PaymentCardController {

    private final CardService cardService;
    private final PaymentCardMapper cardMapper;
    private final AccessGuard accessGuard;

    public PaymentCardController(CardService cardService,
                                 PaymentCardMapper cardMapper,
                                 AccessGuard accessGuard) {
        this.cardService = cardService;
        this.cardMapper = cardMapper;
        this.accessGuard = accessGuard;
    }

    @PostMapping("/users/{userId}/cards")
    public ResponseEntity<PaymentCardResponse> createCard(@PathVariable Long userId,
                                                          @Valid @RequestBody PaymentCardRequest request) {
        accessGuard.checkUserAccess(userId);

        PaymentCard entity = cardMapper.toEntity(request);
        PaymentCard created = cardService.createCard(userId, entity);
        PaymentCardResponse response = cardMapper.toResponse(created);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentCardResponse> getCard(@PathVariable Long id) {
        accessGuard.checkCardAccess(id);

        PaymentCard card = cardService.getById(id);
        PaymentCardResponse response = cardMapper.toResponse(card);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/users/{userId}/cards")
    public ResponseEntity<PageResponse<PaymentCardResponse>> getCardsByUser(
            @PathVariable Long userId,
            Pageable pageable) {
        accessGuard.checkUserAccess(userId);

        Page<PaymentCard> page = cardService.getByUserId(userId, pageable);
        Page<PaymentCardResponse> dtoPage = page.map(cardMapper::toResponse);
        return ResponseEntity.ok(PageResponse.from(dtoPage));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PaymentCardResponse> updateCard(@PathVariable Long id,
                                                          @Valid @RequestBody PaymentCardRequest request) {
        accessGuard.checkCardAccess(id);

        PaymentCard existing = cardService.getById(id);
        cardMapper.updateEntity(request, existing);
        PaymentCard updated = cardService.updateCard(id, existing);
        PaymentCardResponse response = cardMapper.toResponse(updated);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/activate")
    public ResponseEntity<PaymentCardResponse> activateCard(@PathVariable Long id) {
        accessGuard.checkCardAccess(id);

        PaymentCard card = cardService.activate(id);
        PaymentCardResponse response = cardMapper.toResponse(card);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<PaymentCardResponse> deactivateCard(@PathVariable Long id) {
        accessGuard.checkCardAccess(id);

        PaymentCard card = cardService.deactivate(id);
        PaymentCardResponse response = cardMapper.toResponse(card);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCard(@PathVariable Long id) {
        accessGuard.checkCardAccess(id);

        cardService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<PageResponse<PaymentCardResponse>> getAllCards(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String surname,
            @RequestParam(required = false) Boolean active,
            Pageable pageable) {


        Specification<PaymentCard> spec = CardSpecifications.buildFilter(name, surname, active);
        Page<PaymentCard> page = cardService.getAll(spec, pageable);
        Page<PaymentCardResponse> dtoPage = page.map(cardMapper::toResponse);
        return ResponseEntity.ok(PageResponse.from(dtoPage));
    }
}