package com.justwatch.api.repository;

import com.justwatch.api.model.VideoExtra;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface VideoExtraRepository extends JpaRepository<VideoExtra, Long> {

    /** Ek bilgisi henüz çekilmemiş filmler, en yüksek puanlı önce. Satır: [id, tmdbId]. */
    @Query("select v.id, v.tmdbId from Video v where v.tmdbId is not null "
            + "and not exists (select 1 from VideoExtra e where e.videoId = v.id) order by v.rating desc nulls last")
    List<Object[]> findMissing(Pageable pageable);
}
