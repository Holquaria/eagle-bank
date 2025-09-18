package com.eaglebank.transaction.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        UUID accountId,
        String type,           // "DEPOSIT" | "WITHDRAWAL"
        BigDecimal amount,
        BigDecimal balanceAfter,
        Instant createdAt
) {}
