package com.eaglebank.user.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @Email @NotBlank String email,
        @NotBlank @Size(min = 2, max = 100) String fullName,
        @NotBlank @Size(min = 8, max = 100)
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
        String password
) {}
