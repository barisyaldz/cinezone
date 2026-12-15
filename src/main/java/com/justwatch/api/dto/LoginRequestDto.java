package com.justwatch.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LoginRequestDto {

    @Email
    @NotBlank(message = "E-posta zorunludur.")
    private String email;

    @NotBlank(message = "Şifre zorunludur.")
    @Size(min = 6, max = 64, message = "Şifre 6-64 karakter arasında olmalıdır.")
    private String password;

    public LoginRequestDto() {
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
