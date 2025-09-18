package com.eaglebank.account;

import com.eaglebank.account.api.AccountResponse;
import com.eaglebank.account.api.CreateAccountRequest;
import com.eaglebank.user.User;
import com.eaglebank.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.Currency;
import java.util.Locale;
import java.util.List;
import java.util.stream.Collectors;
import java.util.UUID;

@Service
public class AccountService {
    private final AccountRepository accounts;
    private final UserRepository users;
    private final SecureRandom random = new SecureRandom();

    public AccountService(AccountRepository accounts, UserRepository users) {
        this.accounts = accounts;
        this.users = users;
    }

    @Transactional
    public AccountResponse createFor(String ownerEmail, CreateAccountRequest req) {
        // 1) Resolve owner
        User owner = users.findByEmail(ownerEmail).orElseThrow();

        // 2) Normalize + validate currency
        String code = req.currency().trim().toUpperCase(Locale.ROOT);
        try { Currency.getInstance(code); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Unsupported currency: " + code); }

        // 3) Retry a few times on unique collisions
        for (int attempt = 0; attempt < 3; attempt++) {
            Account account = new Account();
            account.setOwner(owner);
            account.setAccountNumber(generateAccountNumber());
            account.setCurrency(code);
            account.setBalance(BigDecimal.ZERO);

            try {
                Account saved = accounts.saveAndFlush(account);
                return new AccountResponse(
                        saved.getId(),
                        saved.getAccountNumber(),
                        saved.getCurrency(),
                        saved.getBalance(),
                        saved.getCreatedAt()
                );
            } catch (DataIntegrityViolationException ex) {
                if (attempt == 2) throw ex; // give up after 3 tries → your @ControllerAdvice maps to 409
                // else loop and try a new number
            }
        }

        throw new IllegalStateException("Could not create account after retries");
    }

    private String generateAccountNumber() {
        StringBuilder sb = new StringBuilder("EB");
        for (int i = 0; i < 16; i++) sb.append(random.nextInt(10));
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> listFor(String ownerEmail) {
        var owner = users.findByEmail(ownerEmail).orElseThrow();
        var list = accounts.findByOwner_Id(owner.getId());
        return list.stream()
                .map(a -> new AccountResponse(
                        a.getId(), a.getAccountNumber(), a.getCurrency(), a.getBalance(), a.getCreatedAt()
                ))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public AccountResponse getFor(String ownerEmail, UUID accountId) {
        var owner = users.findByEmail(ownerEmail).orElseThrow();
        var account = accounts.findById(accountId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));

        if (!account.getOwner().getId().equals(owner.getId())) {
            throw new AccessDeniedException("Forbidden");
        }

        return new AccountResponse(
                account.getId(),
                account.getAccountNumber(),
                account.getCurrency(),
                account.getBalance(),
                account.getCreatedAt()
        );
    }
}
