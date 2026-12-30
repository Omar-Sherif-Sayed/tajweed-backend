package io.github.omarsherifsayed.tajweed.business.topic.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * The groups and the subjects as {@value #FILE} lists them: names, titles and keys only — no text of a book is in the repository.
 *
 * @param groups the groups, in their order
 * @param topics the subjects, in their order inside each group
 * @param marks  the marks of sunnah.com that name another ayah than the one written beside them: by the chapter's key, the ayah
 *               marked and the ayah written ({@code 35:39} to {@code 35:41}); {@code tools/check-topic-marks.py} finds them
 */
public record TopicManifest(List<Group> groups, List<Subject> topics, Map<String, Map<String, String>> marks) {

    /** The list. */
    public static final String FILE = "content/reviewed/topics.json";

    /**
     * A group of subjects.
     *
     * @param code   its code
     * @param nameAr its Arabic name
     */
    public record Group(String code, String nameAr) {
    }

    /**
     * A subject.
     *
     * @param code     its code
     * @param group    its group's code
     * @param nameAr   its Arabic name
     * @param status   {@code DRAFT}, or {@code REVIEWED} when it may be shown
     * @param opening  the passage it opens with ({@code 83:4-6}), quoted in one of its chapters, or {@code null}
     * @param tafsir   a pattern of the words that name it in an explanation, or {@code null}
     * @param links    the codes of the subjects linked to it
     * @param stations its path
     */
    public record Subject(String code, String group, String nameAr, String status, String opening, String tafsir,
                          List<String> links, List<Station> stations) {
    }

    /**
     * A station.
     *
     * @param title        its title: words of the chapter title
     * @param tafsir       a pattern of the words that name it in an explanation, or {@code null}
     * @param tafsirExcept the ayahs the pattern finds in another sense ({@code 39:71}), or {@code null}
     * @param links        the codes of the subjects it leads to, or {@code null}
     * @param quoted       the passages its chapters quote without a mark ({@code 83:4-6}), each compared with the chapter's words, or
     *                     {@code null}
     * @param chapters     its chapters: {@code collection/book/chapter_key} of sunnah.com ({@code bukhari/81/42.00}), or
     *                     {@code CODE/section/position} of the other books of hadith ({@code SUNAN_DARIMI/20/79}), then
     *                     {@code CODE/position} of the scholars' books ({@code TADHKIRA/114}), by the years their authors died in;
     *                     after a colon, the places of the texts meant when it is not the whole chapter ({@code NUZHAT_IDRISI/5:11-12})
     */
    public record Station(String title, String tafsir, List<String> tafsirExcept, List<String> links, List<String> quoted,
                          List<String> chapters) {
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static TopicManifest read() {
        try (InputStream in = TopicManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, TopicManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
