package io.github.omarsherifsayed.tajweed.business.life.scheduler;

import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * The groups and the lives as {@value #FILE} lists them: names, titles, keys and the few words of a date only — no text of a book is in the
 * repository.
 *
 * @param groups the groups, in their order inside each part
 * @param lives  the lives, in their order inside each part
 */
public record LifeManifest(List<Group> groups, List<Life> lives) {

    /** The list. */
    public static final String FILE = "content/reviewed/lives.json";

    /**
     * A group.
     *
     * @param part    its part
     * @param code    its code
     * @param nameAr  its Arabic name
     * @param from    its first chapter of Ibn Hisham, or {@code null}
     * @param to      its last chapter there, or {@code null}
     * @param hadiths the hadiths it opens with, {@code collection/number}, or {@code null}
     */
    public record Group(LifePart part, String code, String nameAr, Integer from, Integer to, List<String> hadiths) {
    }

    /**
     * A life.
     *
     * @param part     its part
     * @param code     its code
     * @param nameAr   its Arabic name
     * @param diedAh   the Hijri year of death as the source of one of the books here records it, or {@code null}
     * @param status   {@code DRAFT}, or {@code REVIEWED} when it may be shown
     * @param groups   the codes of its groups
     * @param names    the ayahs a prophet's name stands in: {@code 2:31}, or {@code 3:84x2} when it stands there twice; or {@code null}
     * @param chapters its chapters, the books of hadith first, then the scholars' books by the years their authors died in; or {@code null}
     * @param dates    the date in a chapter's own words, by the chapter's key, or {@code null}
     * @param links    the kinships the Quran states of him, or {@code null}
     * @param books    a scholar's books here: a collection's name, a book's code or a tafsir's id; or {@code null}
     */
    public record Life(LifePart part, String code, String nameAr, Integer diedAh, String status, List<String> groups, List<String> names,
                       List<String> chapters, Map<String, String> dates, List<Link> links, List<String> books) {
    }

    /**
     * A kinship.
     *
     * @param to   the other's code
     * @param kind what the other is to him: {@code CHILD} or {@code BROTHER}
     * @param ayah the ayah that states it
     */
    public record Link(String to, String kind, String ayah) {
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static LifeManifest read() {
        try (InputStream in = LifeManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, LifeManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
