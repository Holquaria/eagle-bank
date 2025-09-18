package com.eaglebank.user;

import com.eaglebank.user.api.CreateUserRequest;
import com.eaglebank.user.api.UserResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.Locale;

@Service
public class UserService {
    private final UserRepository repo;
    private final PasswordEncoder encoder;

    public UserService(UserRepository repo, PasswordEncoder encoder) {
        this.repo = repo; this.encoder = encoder;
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
}
