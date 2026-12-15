package com.justwatch.api.dto;

public class DataQualityDto {

    private long total;
    private long fullyComplete;

    private long missingPoster;
    private long missingBackdrop;
    private long missingGenre;
    private long missingRating;
    private long missingTrailer;
    private long missingDescription;
    private long missingReleaseDate;

    // percentages (0-100)
    private double pctComplete;
    private double pctMissingPoster;
    private double pctMissingBackdrop;
    private double pctMissingGenre;
    private double pctMissingRating;
    private double pctMissingTrailer;
    private double pctMissingDescription;
    private double pctMissingReleaseDate;

    public DataQualityDto() {}

    public static DataQualityDto of(long total, long fullyComplete,
                                    long missingPoster, long missingBackdrop,
                                    long missingGenre, long missingRating,
                                    long missingTrailer, long missingDescription,
                                    long missingReleaseDate) {
        DataQualityDto d = new DataQualityDto();
        d.total = total;
        d.fullyComplete = fullyComplete;
        d.missingPoster = missingPoster;
        d.missingBackdrop = missingBackdrop;
        d.missingGenre = missingGenre;
        d.missingRating = missingRating;
        d.missingTrailer = missingTrailer;
        d.missingDescription = missingDescription;
        d.missingReleaseDate = missingReleaseDate;

        double t = total == 0 ? 1 : total;
        d.pctComplete = round((double) fullyComplete / t * 100);
        d.pctMissingPoster = round((double) missingPoster / t * 100);
        d.pctMissingBackdrop = round((double) missingBackdrop / t * 100);
        d.pctMissingGenre = round((double) missingGenre / t * 100);
        d.pctMissingRating = round((double) missingRating / t * 100);
        d.pctMissingTrailer = round((double) missingTrailer / t * 100);
        d.pctMissingDescription = round((double) missingDescription / t * 100);
        d.pctMissingReleaseDate = round((double) missingReleaseDate / t * 100);
        return d;
    }

    private static double round(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    public long getTotal() { return total; }
    public long getFullyComplete() { return fullyComplete; }
    public long getMissingPoster() { return missingPoster; }
    public long getMissingBackdrop() { return missingBackdrop; }
    public long getMissingGenre() { return missingGenre; }
    public long getMissingRating() { return missingRating; }
    public long getMissingTrailer() { return missingTrailer; }
    public long getMissingDescription() { return missingDescription; }
    public long getMissingReleaseDate() { return missingReleaseDate; }
    public double getPctComplete() { return pctComplete; }
    public double getPctMissingPoster() { return pctMissingPoster; }
    public double getPctMissingBackdrop() { return pctMissingBackdrop; }
    public double getPctMissingGenre() { return pctMissingGenre; }
    public double getPctMissingRating() { return pctMissingRating; }
    public double getPctMissingTrailer() { return pctMissingTrailer; }
    public double getPctMissingDescription() { return pctMissingDescription; }
    public double getPctMissingReleaseDate() { return pctMissingReleaseDate; }
}
