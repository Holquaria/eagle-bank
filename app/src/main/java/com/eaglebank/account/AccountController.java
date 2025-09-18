package com.eaglebank.account;

import com.eaglebank.account.api.AccountResponse;
import com.eaglebank.account.api.CreateAccountRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/accounts")
public class AccountController {

    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<AccountResponse> create(
            @Valid @RequestBody CreateAccountRequest req,
            @AuthenticationPrincipal UserDetails principal
    ) {
        // principal.getUsername() is the authenticated user's email from the JWT
        AccountResponse resp = service.createFor(principal.getUsername(), req);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(resp.id())  // if CreateAccountRequest is a class, this still compiles because id() is on the response record
                .toUri();

        return ResponseEntity.created(location).body(resp);
    }

    @GetMapping
    public ResponseEntity<List<AccountResponse>> list(@AuthenticationPrincipal UserDetails principal) {
        return ResponseEntity.ok(service.listFor(principal.getUsername()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AccountResponse> getById(
            @PathVariable UUID id,
            @AuthenticationPrincipal org.springframework.security.core.userdetails.UserDetails principal
    ) {
        return ResponseEntity.ok(service.getFor(principal.getUsername(), id));
    }
}
