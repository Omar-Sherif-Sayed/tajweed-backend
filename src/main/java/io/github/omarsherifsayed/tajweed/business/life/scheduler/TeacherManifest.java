package io.github.omarsherifsayed.tajweed.business.life.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * Who learnt from whom, as {@value #FILE} lists it: the two lives and the place of the sentence that says so, never the sentence.
 *
 * @param about what the file is
 * @param links the links
 */
public record TeacherManifest(String about, List<Link> links) {

    /** The list. */
    public static final String FILE = "content/reviewed/teachers.json";

    /**
     * A link.
     *
     * @param student the one who learnt: {@code SCHOLAR/nafi}
     * @param teacher the one he learnt from
     * @param manner  {@code STUDIED} or {@code NARRATED}
     * @param place   where the sentence stands: {@code BOOK/chapter:item}
     * @param words   its first and its last word there, from 1
     */
    public record Link(String student, String teacher, String manner, String place, List<Integer> words) {
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static TeacherManifest read() {
        try (InputStream in = TeacherManifest.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, TeacherManifest.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
