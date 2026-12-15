package com.justwatch.api.security;

import com.justwatch.api.model.User;
import com.justwatch.api.support.Fixtures;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class TwoFactorPolicyTest {

    @ParameterizedTest(name = "{0} {1}, açık={2}, muaf={3} -> {4}")
    @CsvSource(nullValues = "-", value = {
            "USER,       ada@gmail.com,          true,  ornek.test, false",
            "ADMIN,      ada@gmail.com,          true,  ornek.test, true",
            "SUPERADMIN, ada@gmail.com,          true,  -,          true",
            "ADMIN,      ada@gmail.com,          false, -,          false",
            "ADMIN,      ada@ornek.test,         true,  ornek.test, false",
            "ADMIN,      ada@ornek.test,         true,  -,          true",
            "ADMIN,      ada@baska-ornek.test,   true,  ornek.test, true",
            "ADMIN,      ada@gmail.com,          true,  gmail.com,  true",
            "ADMIN,      ada@gmail.com,          true,  '',         true",
    })
    @DisplayName("e-posta kodu yalnız yöneticilerden istenir; gerçek alan adı muaf tutulamaz")
    void requiredFor(String role, String email, boolean enabled, String exempt, boolean expected) {
        User user = Fixtures.user(1L, role);
        user.setEmail(email);
        assertThat(TwoFactorPolicy.requiredFor(user, enabled, exempt)).isEqualTo(expected);
    }
}
