package com.justwatch.api.security;

import com.justwatch.api.model.User;

import java.util.Locale;

/** Hangi hesabın girişte e-posta kodu girmesi gerektiği. Hem giriş (UserService) hem JWT filtresi kullanır. */
public final class TwoFactorPolicy {

    private TwoFactorPolicy() {}

    /**
     * @param exemptDomain yerel deneme hesaplarının alan adı (ör. ornek.test). Yalnız ".test" ile biten
     *                     adresler muaf olabilir: bu alan adları internette yoktur, e-posta alamaz.
     *                     Gerçek bir adres ayar hatasıyla bile muaf tutulamaz.
     */
    public static boolean requiredFor(User user, boolean enabled, String exemptDomain) {
        if (!enabled) return false;
        if (!"ADMIN".equals(user.getRole()) && !"SUPERADMIN".equals(user.getRole())) return false;
        return !isExempt(user.getEmail(), exemptDomain);
    }

    private static boolean isExempt(String email, String exemptDomain) {
        if (email == null || exemptDomain == null) return false;
        String domain = exemptDomain.trim().toLowerCase(Locale.ROOT);
        return domain.endsWith(".test") && email.toLowerCase(Locale.ROOT).endsWith("@" + domain);
    }
}
