package com.eaglebank.user;

import com.eaglebank.user.api.CreateUserRequest;
import com.eaglebank.user.api.UserResponse;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/v1/users")
public class UserController {
    private static final Logger log = LoggerFactory.getLogger(UserController.class);

    private final UserService service;
    private final UserRepository repo;

    public UserController(UserService service, UserRepository repo) {
        this.service = service;
        this.repo = repo;
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest req) {

        log.debug("Create user request email='{}'", req.email());
        UserResponse resp = service.create(req);
        log.debug("User created id='{}'", resp.id());

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()       // /v1/users
                .path("/{id}")              // -> /v1/users/{id}
                .buildAndExpand(resp.id())
                .toUri();

        return ResponseEntity.created(location).body(resp);
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal UserDetails principal) {
        var user = repo.findByEmail(principal.getUsername()).orElseThrow();
        return ResponseEntity.ok(new UserResponse(
                user.getId(), user.getEmail(), user.getFullName(), user.getCreatedAt()
        ));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getById(
            @org.springframework.web.bind.annotation.PathVariable java.util.UUID userId,
            @org.springframework.security.core.annotation.AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails principal
    ) {
        var me = repo.findByEmail(principal.getUsername()).orElseThrow();
        if (!me.getId().equals(userId)) {
            // Prefer 403 to avoid user-id enumeration;
            throw new org.springframework.security.access.AccessDeniedException("Forbidden");
        }
        return ResponseEntity.ok(new UserResponse(
                me.getId(), me.getEmail(), me.getFullName(), me.getCreatedAt()
        ));
    }
}
