package com.justwatch.api.dto;

import com.justwatch.api.config.AllowedEmailDomain;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RegisterRequestDto {

    @Email(message = "Geçerli bir e-posta adresi girin")
    @NotBlank(message = "E-posta zorunludur")
    @AllowedEmailDomain
    private String email;

    @NotBlank(message = "Şifre zorunludur.")
    @Size(min = 6, max = 64, message = "Şifre 6-64 karakter arasında olmalıdır.")
    private String password;

    @NotBlank(message = "Görünen ad zorunludur.")
    @Size(min = 2, max = 50, message = "Görünen ad 2-50 karakter arasında olmalıdır.")
    private String displayName;

    public RegisterRequestDto() {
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

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
}
