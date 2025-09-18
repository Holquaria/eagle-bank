package com.eaglebank.account;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AccountRepository extends JpaRepository<Account, UUID> {
    List<Account> findByOwner_Id(UUID ownerId);
    Optional<Account> findByIdAndOwner_Id(UUID id, UUID ownerId);
    boolean existsByAccountNumber(String accountNumber);
    boolean existsByOwner_Id(java.util.UUID ownerId);
}