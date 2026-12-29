package io.github.omarsherifsayed.tajweed.business.life.service;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The parts of the Lives as the tables name them. The Caliphs are a group of the Companions.
 */
@Getter
@RequiredArgsConstructor
public enum LifePart {

    /** The prophets the Quran names. */
    PROPHET("prophets"),

    /** The events of the Prophet's biography ﷺ. */
    SEERAH("seerah"),

    /** The Companions. */
    COMPANION("companions"),

    /** The scholars of Islam. */
    SCHOLAR("scholars");

    /** The part in an address. */
    private final String path;

    /**
     * The part an address asks for.
     *
     * @param path its name there
     * @return the part, or empty for another word
     */
    public static Optional<LifePart> of(String path) {
        return Arrays.stream(values()).filter(p -> p.path.equals(path)).findFirst();
    }
}
