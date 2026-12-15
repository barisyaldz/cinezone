package com.justwatch.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class VerifyEmailCodeRequestDto {

    @Email
    @NotBlank
    private String email;

    @NotBlank
    @Pattern(regexp = "\\d{6}", message = "Doğrulama kodu 6 haneli olmalıdır")
    private String code;

    public String getEmail() { return email; }
    public String getCode() { return code; }
    public void setEmail(String email) { this.email = email; }
    public void setCode(String code) { this.code = code; }
}
