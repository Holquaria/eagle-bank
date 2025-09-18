package com.eaglebank.transaction.api;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.math.BigDecimal;

/**
 * Request to create a transaction on an account.
 * We accept type case-insensitively ("deposit" or "withdrawal") and normalize in the service.
 */
public record CreateTransactionRequest(
        @NotBlank
        @Pattern(regexp = "(?i)deposit|withdrawal", message = "type must be deposit or withdrawal")
        String type,

        @DecimalMin(value = "0.01", message = "amount must be >= 0.01")
        BigDecimal amount
) {}
