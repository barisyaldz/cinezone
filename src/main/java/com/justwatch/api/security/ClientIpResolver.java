package com.justwatch.api.security;

import jakarta.servlet.http.HttpServletRequest;

/**
 * İsteğin geldiği gerçek IP adresini çıkarır.
 *
 * DIKKAT: X-Forwarded-For istemci tarafından uydurulabilir. Bu değer yalnızca
 * uygulamanın önünde GÜVENDİĞİN bir proxy (nginx, load balancer) varsa anlamlıdır.
 * Proxy yoksa app.trust-proxy=false bırakılmalı, aksi halde saldırgan istediği
 * IP yi göndererek IP bazlı kuralları atlatabilir.
 */
public final class ClientIpResolver {

    private static final String[] PROXY_HEADERS = {
            "X-Forwarded-For",
            "X-Real-IP",
            "CF-Connecting-IP"
    };

    private ClientIpResolver() {}

    public static String resolve(HttpServletRequest request, boolean trustProxy) {
        if (request == null) {
            return null;
        }

        if (trustProxy) {
            for (String header : PROXY_HEADERS) {
                String value = request.getHeader(header);
                if (value != null && !value.isBlank()) {
                    // X-Forwarded-For: istemci, proxy1, proxy2 -> ilki gerçek istemci
                    String first = value.split(",")[0].trim();
                    if (!first.isEmpty()) {
                        return normalize(first);
                    }
                }
            }
        }

        return normalize(request.getRemoteAddr());
    }

    /** IPv6 loopback ve IPv4-mapped adresleri okunur hale getirir. */
    private static String normalize(String ip) {
        if (ip == null || ip.isBlank()) {
            return null;
        }
        String trimmed = ip.trim();
        if ("0:0:0:0:0:0:0:1".equals(trimmed) || "::1".equals(trimmed)) {
            return "127.0.0.1";
        }
        if (trimmed.startsWith("::ffff:")) {
            return trimmed.substring(7);
        }
        return trimmed;
    }

    /** Yerel/özel ağlar için konum sorgulamak anlamsızdır. */
    public static boolean isPrivate(String ip) {
        if (ip == null || ip.isBlank()) {
            return true;
        }
        return ip.startsWith("127.")
                || ip.startsWith("10.")
                || ip.startsWith("192.168.")
                || ip.startsWith("172.16.") || ip.startsWith("172.17.")
                || ip.startsWith("172.18.") || ip.startsWith("172.19.")
                || ip.startsWith("172.2") || ip.startsWith("172.30.") || ip.startsWith("172.31.")
                || ip.startsWith("169.254.")
                || ip.startsWith("fc") || ip.startsWith("fd")
                || "::1".equals(ip);
    }
}
