package com.justwatch.api.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class SchemaPatches {

    private static final Logger log = LoggerFactory.getLogger(SchemaPatches.class);

    private final JdbcTemplate jdbc;

    public SchemaPatches(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void apply() {
        
        jdbc.execute(
            "ALTER TABLE video_comments ADD COLUMN IF NOT EXISTS is_edited BOOLEAN NOT NULL DEFAULT false"
        );
        // Hibernate, @Enumerated kolonuna tablo ilk oluşurken enum değerlerinin CHECK listesini
        // koyar ve ddl-auto=update bu listeyi bir daha güncellemez: QuestType'a yeni tür
        // eklenince (MUST_WATCH_COUNT, MESSAGE_POINTS) kayıt patlar. Değer zaten Java enum'u
        // ile doğrulanıyor; kısıt kaldırılır. Flyway'e geçince (B3) bu satır migration olur.
        jdbc.execute("ALTER TABLE quests DROP CONSTRAINT IF EXISTS quests_type_check");
        // Aynı sebep: SupportCategory'ye BAN_APPEAL eklendi.
        jdbc.execute("ALTER TABLE support_tickets DROP CONSTRAINT IF EXISTS support_tickets_category_check");
        jdbc.execute("ALTER TABLE staff_support_categories DROP CONSTRAINT IF EXISTS staff_support_categories_category_check");
        createSearchIndexes();
    }

    /**
     * Arama "%metin%" biçiminde: normal dizin kullanılamaz, her arama tüm filmleri okurdu. pg_trgm üçlü harf
     * dizini bunu çözer. Yalnız PostgreSQL'de vardır; kurulamazsa arama yavaş ama doğru çalışmaya devam eder.
     */
    private void createSearchIndexes() {
        try {
            String product = jdbc.execute((java.sql.Connection c) -> c.getMetaData().getDatabaseProductName());
            if (!"PostgreSQL".equals(product)) return;
            jdbc.execute("CREATE EXTENSION IF NOT EXISTS pg_trgm");
            for (String column : new String[]{"title", "local_title", "original_title", "description", "genre"}) {
                jdbc.execute("CREATE INDEX IF NOT EXISTS idx_video_" + column + "_trgm ON video USING gin (lower(" + column + ") gin_trgm_ops)");
            }
            for (String column : new String[]{"rating", "release_date", "created_at"}) {
                jdbc.execute("CREATE INDEX IF NOT EXISTS idx_video_" + column + " ON video (" + column + ")");
            }
        } catch (DataAccessException e) {
            log.warn("Arama dizinleri kurulamadı; arama yavaş çalışabilir.", e);
        }
    }
}
