package com.justwatch.api.model;

/**
 * İşlem geçmişindeki hedef.
 *
 * @param subjectUserId işlemden etkilenen kullanıcı; yoksa null
 */
public record AuditTarget(String type, Long id, String label, Long subjectUserId) {

    public static AuditTarget user(User user) {
        return new AuditTarget("USER", user.getId(), user.getDisplayName() + " (" + user.getEmail() + ")", user.getId());
    }

    public static AuditTarget video(Video video) {
        return new AuditTarget("VIDEO", video.getId(), video.getTitle(), null);
    }

    public static AuditTarget of(String type, Long id, String label) {
        return new AuditTarget(type, id, label, null);
    }

    public AuditTarget about(Long userId) {
        return new AuditTarget(type, id, label, userId);
    }
}
