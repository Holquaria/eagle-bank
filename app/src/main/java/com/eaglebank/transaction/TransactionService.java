package com.eaglebank.transaction;

import com.eaglebank.account.Account;
import com.eaglebank.account.AccountRepository;
import com.eaglebank.transaction.api.CreateTransactionRequest;
import com.eaglebank.transaction.api.TransactionResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.List;
import java.util.UUID;

@Service
public class TransactionService {
    private final AccountRepository accounts;
    private final TransactionRepository txRepo;

    public TransactionService(AccountRepository accounts, TransactionRepository txRepo) {
        this.accounts = accounts;
        this.txRepo = txRepo;
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> list(String requesterEmail, UUID accountId) {
        var account = accounts.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        if (!account.getOwner().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("Forbidden");
        }
        return txRepo.findByAccount_IdOrderByCreatedAtDesc(accountId).stream()
                .map(tx -> new TransactionResponse(
                        tx.getId(),
                        account.getId(),
                        tx.getType().name(),
                        tx.getAmount(),
                        tx.getBalanceAfter(),
                        tx.getCreatedAt()
                ))
                .toList();
    }

    @Transactional
    public TransactionResponse create(String requesterEmail, UUID accountId, CreateTransactionRequest req) {
        Account account = accounts.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        if (!account.getOwner().getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("Forbidden");
        }

        // Normalize & validate type
        Transaction.Type type = switch (req.type().trim().toUpperCase(Locale.ROOT)) {
            case "DEPOSIT" -> Transaction.Type.DEPOSIT;
            case "WITHDRAWAL" -> Transaction.Type.WITHDRAWAL;
            default -> throw new IllegalArgumentException("type must be deposit or withdrawal");
        };

        // Normalize amount to 2dp
        BigDecimal amount = req.amount().setScale(2, RoundingMode.HALF_UP);
        if (amount.compareTo(new BigDecimal("0.01")) < 0) {
            throw new IllegalArgumentException("amount must be >= 0.01");
        }

        BigDecimal newBalance = switch (type) {
            case DEPOSIT -> account.getBalance().add(amount);
            case WITHDRAWAL -> {
                if (account.getBalance().compareTo(amount) < 0) throw new InsufficientFundsException();
                yield account.getBalance().subtract(amount);
            }
        };

        // Update account balance (managed entity; JPA will flush on commit)
        account.setBalance(newBalance);

        // Create transaction row
        Transaction tx = new Transaction();
        tx.setAccount(account);
        tx.setType(type);
        tx.setAmount(amount);
        tx.setBalanceAfter(newBalance);

        Transaction saved = txRepo.save(tx);

        return new TransactionResponse(
                saved.getId(),
                account.getId(),
                saved.getType().name(),
                saved.getAmount(),
                saved.getBalanceAfter(),
                saved.getCreatedAt()
        );
    }
}
