package com.eaglebank.transaction;

import com.eaglebank.transaction.api.CreateTransactionRequest;
import com.eaglebank.transaction.api.TransactionResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/v1/accounts/{accountId}/transactions")
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> create(
            @PathVariable UUID accountId,
            @Valid @RequestBody CreateTransactionRequest req,
            @AuthenticationPrincipal UserDetails principal
    ) {
        TransactionResponse resp = service.create(principal.getUsername(), accountId, req);

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{txId}")
                .buildAndExpand(resp.id())
                .toUri();

        return ResponseEntity.created(location).body(resp);
    }

    @GetMapping
    public ResponseEntity<List<TransactionResponse>> list(
            @PathVariable UUID accountId,
            @AuthenticationPrincipal UserDetails principal
    ) {
        return ResponseEntity.ok(service.list(principal.getUsername(), accountId));
    }
}
