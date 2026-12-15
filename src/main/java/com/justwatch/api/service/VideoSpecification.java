package com.justwatch.api.service;

import com.justwatch.api.model.Video;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public final class VideoSpecification {

    private VideoSpecification() {
    }

    
    public static Specification<Video> isPublishable() {
        return (root, cq, cb) -> cb.and(
                cb.isNotNull(root.get("posterPath")),
                cb.notEqual(cb.trim(root.<String>get("posterPath")), ""),
                cb.isNotNull(root.get("youtubeTrailerId")),
                cb.notEqual(cb.trim(root.<String>get("youtubeTrailerId")), "")
        );
    }

    /** @deprecated Kullanın: isPublishable() */
    public static Specification<Video> hasPoster() {
        return isPublishable();
    }

    public static Specification<Video> build(String query, String genre,
                                             Double minRating, Double maxRating,
                                             Integer year, Integer fromYear, Integer toYear) {
        return build(query, genre, minRating, maxRating, year, fromYear, toYear, null, null);
    }

    public static Specification<Video> build(String query, String genre,
                                             Double minRating, Double maxRating,
                                             Integer year, Integer fromYear, Integer toYear,
                                             Integer minDuration, Integer maxDuration) {
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.and(
                    cb.isNotNull(root.get("posterPath")),
                    cb.notEqual(cb.trim(root.<String>get("posterPath")), ""),
                    cb.isNotNull(root.get("youtubeTrailerId")),
                    cb.notEqual(cb.trim(root.<String>get("youtubeTrailerId")), "")
            ));

            if (query != null && !query.isBlank()) {
                // ROOT şart: Türkçe Windows'ta "Inception" -> "ınception" olur ve hiçbir şey bulunmazdı.
                String like = "%" + query.trim().toLowerCase(java.util.Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("localTitle")), like),
                        cb.like(cb.lower(root.get("originalTitle")), like),
                        cb.like(cb.lower(root.get("description")), like)
                ));
            }

            if (genre != null && !genre.isBlank()) {
                String[] genres = genre.split(",");
                if (genres.length == 1) {
                    predicates.add(cb.like(cb.lower(root.get("genre")), "%" + genres[0].trim().toLowerCase(java.util.Locale.ROOT) + "%"));
                } else {
                    jakarta.persistence.criteria.Predicate[] genrePredicates = new jakarta.persistence.criteria.Predicate[genres.length];
                    for (int i = 0; i < genres.length; i++) {
                        genrePredicates[i] = cb.like(cb.lower(root.get("genre")), "%" + genres[i].trim().toLowerCase(java.util.Locale.ROOT) + "%");
                    }
                    predicates.add(cb.or(genrePredicates));
                }
            }

            if (minRating != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("rating"), minRating));
            }

            if (maxRating != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("rating"), maxRating));
            }

            if (year != null) {
                predicates.add(cb.between(root.get("releaseDate"),
                        LocalDate.of(year, 1, 1),
                        LocalDate.of(year, 12, 31)));
            } else {
                if (fromYear != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("releaseDate"), LocalDate.of(fromYear, 1, 1)));
                }
                if (toYear != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("releaseDate"), LocalDate.of(toYear, 12, 31)));
                }
            }

            if (minDuration != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("durationMinutes"), minDuration));
            }
            if (maxDuration != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("durationMinutes"), maxDuration));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
