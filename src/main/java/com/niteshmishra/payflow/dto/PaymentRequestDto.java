package com.niteshmishra.payflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class PaymentRequestDto {

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.01", message = "amount must be greater than zero")
    @Schema(description = "Payment amount", example = "500.00")
    private BigDecimal amount;

    @NotBlank(message = "currency is required")
    @Schema(description = "ISO currency code", example = "INR")
    private String currency;

    @NotBlank(message = "idempotencyKey is required")
    @Schema(description = "Client-generated unique key to safely retry this exact payment request",
            example = "order_8f3a2b1c")
    private String idempotencyKey;
}