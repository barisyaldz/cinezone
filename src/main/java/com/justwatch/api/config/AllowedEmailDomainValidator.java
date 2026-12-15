package com.justwatch.api.config;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Set;

public class AllowedEmailDomainValidator implements ConstraintValidator<AllowedEmailDomain, String> {

    private static final Set<String> ALLOWED = Set.of(
        "gmail.com", "googlemail.com",
        "hotmail.com", "hotmail.co.uk", "hotmail.de", "hotmail.fr", "hotmail.it",
        "hotmail.es", "hotmail.com.tr", "hotmail.com.ar", "hotmail.com.br",
        "outlook.com", "outlook.com.tr", "outlook.co.uk", "outlook.de", "outlook.fr",
        "live.com", "live.co.uk", "live.de", "live.fr", "live.com.tr",
        "yahoo.com", "yahoo.co.uk", "yahoo.de", "yahoo.fr", "yahoo.com.tr",
        "yahoo.es", "yahoo.co.jp", "yahoo.com.au", "yahoo.com.ar", "yahoo.com.br",
        "icloud.com", "me.com", "mac.com",
        "protonmail.com", "proton.me",
        "yandex.com", "yandex.ru", "yandex.tr",
        "msn.com", "aol.com", "mail.com", "zoho.com",
        "windowslive.com",
        "ogr.atu.edu.tr", "atu.edu.tr"
    );

    @Override
    public boolean isValid(String email, ConstraintValidatorContext ctx) {
        if (email == null || email.isBlank()) return true; // @NotBlank handles this
        int at = email.lastIndexOf('@');
        if (at < 0) return false;
        String domain = email.substring(at + 1).toLowerCase().trim();
        return ALLOWED.contains(domain);
    }
}
