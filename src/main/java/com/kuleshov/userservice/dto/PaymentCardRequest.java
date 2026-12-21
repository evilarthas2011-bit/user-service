package com.kuleshov.userservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;


public record PaymentCardRequest(
        @NotBlank(message = "Card number must not be blank")
        @Size(min = 16, max = 19, message = "Card number must be between 16 and 19 characters")
        String number,

        @NotBlank(message = "Card holder must not be blank")
        @Size(max = 100, message = "Card holder must not exceed 100 characters")
        String holder,

        @NotBlank(message = "Expiration date must not be blank")
        @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{4}$", message = "Expiration date must be in MM/yyyy format")
        String expirationDate
) {
}