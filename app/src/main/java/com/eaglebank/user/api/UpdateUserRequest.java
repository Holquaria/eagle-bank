package com.eaglebank.user.api;

import jakarta.validation.constraints.Size;

/** PATCH payload. All fields optional; at least one must be present. */
public class UpdateUserRequest {
    @Size(min = 2, max = 100, message = "fullName must be 2–100 characters")
    private String fullName;

    @Size(min = 8, max = 100, message = "password must be 8–100 characters")
    private String password;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}