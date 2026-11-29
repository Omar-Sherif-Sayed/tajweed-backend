package io.github.omarsherifsayed.tajweed.business.mosque.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A half-degree square of the world: its south-west corner times two, so {@code 60:62} is 30° – 30.5° N and
 * 31° – 31.5° E. Small enough to keep a city's mosques together, large enough that a square says little about a person.
 *
 * @param latIndex the southern edge times two, −180 to 179
 * @param lonIndex the western edge times two, −360 to 359
 */
public record MosqueCell(int latIndex, int lonIndex) {

    /** A square as written in a request. */
    private static final Pattern FORMAT = Pattern.compile("(-?\\d{1,3}):(-?\\d{1,3})");

    /**
     * Reads a square.
     *
     * @param text {@code latIndex:lonIndex}
     * @return the square, or {@code null} when the text is not one
     */
    public static MosqueCell parse(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = FORMAT.matcher(text.strip());
        if (!m.matches()) {
            return null;
        }
        int lat = Integer.parseInt(m.group(1));
        int lon = Integer.parseInt(m.group(2));
        return lat >= -180 && lat <= 179 && lon >= -360 && lon <= 359 ? new MosqueCell(lat, lon) : null;
    }

    /**
     * The square a point lies in.
     *
     * @param latitude  the latitude
     * @param longitude the longitude
     * @return its square
     */
    public static MosqueCell of(double latitude, double longitude) {
        return new MosqueCell((int) Math.min(179, Math.floor(latitude * 2)), (int) Math.min(359, Math.floor(longitude * 2)));
    }

    /**
     * The square as written in requests and rows.
     *
     * @return {@code latIndex:lonIndex}
     */
    public String key() {
        return latIndex + ":" + lonIndex;
    }

    /**
     * Its southern edge.
     *
     * @return degrees
     */
    public double south() {
        return latIndex / 2.0;
    }

    /**
     * Its northern edge.
     *
     * @return degrees
     */
    public double north() {
        return (latIndex + 1) / 2.0;
    }

    /**
     * Its western edge.
     *
     * @return degrees
     */
    public double west() {
        return lonIndex / 2.0;
    }

    /**
     * Its eastern edge.
     *
     * @return degrees
     */
    public double east() {
        return (lonIndex + 1) / 2.0;
    }
}
