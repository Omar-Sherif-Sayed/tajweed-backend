package io.github.omarsherifsayed.tajweed.business.hadith.search;

import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.ArrayList;
import java.util.List;

/**
 * Cuts the Names of Allah out of a hadith that lists them, each as the book writes it and in the book's order. Nothing
 * is added, corrected or left out: a Name listed twice stays twice.
 */
public final class HadithNames {

    /** The words between the first Name and the second in al-Tirmidhi's narration; they are not a Name. */
    private static final List<String> TAWHID = SearchWords.words("الذي لا إله إلا هو");

    /** «مالك الملك», one Name of two words. */
    private static final List<String> OWNER = SearchWords.words("مالك الملك");

    /** «ذو», the first of a Name of three words: «ذو الجلال والإكرام», «ذو القوة المتين». */
    private static final String POSSESSOR = SearchWords.words("ذو").getFirst();

    /**
     * Not instantiated: static methods only.
     */
    private HadithNames() {
    }

    /**
     * The Names of a list.
     *
     * @param body   the hadith, as stored
     * @param before the words just before the first Name
     * @param last   the words the list ends with, the last Name among them
     * @return the Names; none when the hadith does not hold these words
     */
    public static List<String> of(String body, String before, String last) {
        List<String> shown = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        for (String word : body.replaceAll("<[^>]*>", " ").split("\\s+")) {
            String key = SearchWords.plain(word).strip();
            if (!key.isEmpty()) {
                shown.add(word);
                keys.add(key);
            }
        }
        int start = after(keys, SearchWords.words(before), 0);
        int end = start < 0 ? -1 : after(keys, SearchWords.words(last), start);
        if (end < 0) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        int i = start;
        while (i < end) {
            if (after(keys, TAWHID, i) == i + TAWHID.size()) {
                i += TAWHID.size();
                continue;
            }
            int length = keys.get(i).equals(POSSESSOR) ? 3 : after(keys, OWNER, i) == i + 2 ? 2 : 1;
            names.add(String.join(" ", shown.subList(i, Math.min(i + length, end))));
            i += length;
        }
        return names;
    }

    /**
     * The place just after some words.
     *
     * @param keys  the tidied words of the text
     * @param words the tidied words looked for, one after the other
     * @param from  where to begin
     * @return the place after the first time they stand there, or -1
     */
    private static int after(List<String> keys, List<String> words, int from) {
        for (int i = from; i + words.size() <= keys.size(); i++) {
            if (keys.subList(i, i + words.size()).equals(words)) {
                return i + words.size();
            }
        }
        return -1;
    }
}
