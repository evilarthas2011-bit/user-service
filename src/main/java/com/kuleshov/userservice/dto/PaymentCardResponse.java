package com.kuleshov.userservice.dto;

import java.io.Serializable;
import java.time.LocalDateTime;


public record PaymentCardResponse(
        Long id,
        String number,
        String holder,
        String expirationDate,
        Boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
)  implements Serializable {
}