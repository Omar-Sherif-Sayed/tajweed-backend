package io.github.omarsherifsayed.tajweed.business.cause;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * Which texts of the books are about which ayah, as {@value #FILE} lists them: positions only — no word of a book is in the repository.
 *
 * @param books the books, in the order they are shown
 */
public record RevelationCauses(List<Book> books) {

    /** The list. */
    public static final String FILE = "content/reviewed/revelation-causes.json";

    /**
     * A book on the causes of revelation.
     *
     * @param code   its code among the private books
     * @param sha256 the checksum of the file whose positions these are: another text of the book has other positions
     * @param ayahs  an ayah ({@code 2:6}) → a chapter and its texts about it ({@code 3:4-7,9})
     */
    public record Book(String code, String sha256, Map<String, String> ayahs) {

        /**
         * The texts about an ayah.
         *
         * @param surah the surah
         * @param ayah  the ayah
         * @return the place of the texts, or {@code null} when the book says nothing of it
         */
        public Place place(int surah, int ayah) {
            String texts = ayahs.get(surah + ":" + ayah);
            return texts == null ? null : Place.of(texts);
        }
    }

    /**
     * Texts of one chapter.
     *
     * @param chapter the chapter's place in the book
     * @param items   the places of the texts in the chapter, in order
     */
    public record Place(int chapter, List<Integer> items) {

        /**
         * Reads a place as the list writes it.
         *
         * @param text the chapter, a colon, then the texts ({@code 3:4-7,9})
         * @return the place
         */
        static Place of(String text) {
            int colon = text.indexOf(':');
            List<Integer> items = new ArrayList<>();
            for (String run : text.substring(colon + 1).split(",")) {
                int dash = run.indexOf('-');
                int first = Integer.parseInt(dash < 0 ? run : run.substring(0, dash));
                int last = dash < 0 ? first : Integer.parseInt(run.substring(dash + 1));
                for (int item = first; item <= last; item++) {
                    items.add(item);
                }
            }
            return new Place(Integer.parseInt(text.substring(0, colon)), List.copyOf(items));
        }
    }

    /**
     * Reads the list.
     *
     * @return the list
     */
    public static RevelationCauses read() {
        try (InputStream in = RevelationCauses.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            return JsonMapper.builder().build().readValue(in, RevelationCauses.class);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
    }
}
