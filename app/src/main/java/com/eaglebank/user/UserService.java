package com.eaglebank.user;

import com.eaglebank.user.api.CreateUserRequest;
import com.eaglebank.account.AccountRepository;
import com.eaglebank.user.api.UpdateUserRequest;
import com.eaglebank.user.api.UserResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository repo;
    private final AccountRepository accounts;
    private final PasswordEncoder encoder;

    public UserService(UserRepository repo, AccountRepository accounts, PasswordEncoder encoder) {
        this.repo = repo;
        this.accounts = accounts;
        this.encoder = encoder;
    }

    @Transactional
    public UserResponse create(CreateUserRequest req) {
        String email = req.email().toLowerCase(Locale.ROOT).trim();

        User u = new User();
        u.setEmail(email);
        u.setFullName(req.fullName());
        u.setPasswordHash(encoder.encode(req.password()));

        try {
            var saved = repo.saveAndFlush(u); // flush now to trip the unique constraint here
            return new UserResponse(saved.getId(), saved.getEmail(), saved.getFullName(), saved.getCreatedAt());
        } catch (DataIntegrityViolationException ex) {
            // unique constraint on users.email caught here (handles race conditions)
            throw new EmailAlreadyInUseException(email);
        }
    }

    @Transactional
    public UserResponse update(UUID userId, String requesterEmail, UpdateUserRequest req) {
        var user = repo.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (!user.getEmail().equalsIgnoreCase(requesterEmail)) {
            throw new AccessDeniedException("Forbidden");
        }

        boolean changed = false;
        if (req.getFullName() != null) { user.setFullName(req.getFullName().trim()); changed = true; }
        if (req.getPassword() != null) { user.setPasswordHash(encoder.encode(req.getPassword())); changed = true; }
        if (!changed) throw new IllegalArgumentException("No fields to update");

        var saved = repo.save(user);
        return new UserResponse(saved.getId(), saved.getEmail(), saved.getFullName(), saved.getCreatedAt());
    }

    @Transactional
    public void delete(UUID userId, String requesterEmail) {
        var user = repo.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!user.getEmail().equalsIgnoreCase(requesterEmail)) throw new AccessDeniedException("Forbidden");
        if (accounts.existsByOwner_Id(user.getId())) throw new UserHasAccountsException();
        repo.delete(user);
    }
}
