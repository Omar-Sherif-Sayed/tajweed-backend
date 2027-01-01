package io.github.omarsherifsayed.tajweed.business.hadith.search;

import io.github.omarsherifsayed.tajweed.business.text.search.SearchWords;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tells which of some explained hadiths a text is, by the words alone: every three words that follow each other are compared, as
 * {@link SearchWords} tidies them. Those that many hadiths share («said the Messenger of Allah») do not count. A short
 * hadith needs nearly all of its words, since the names of its narrators alone may be a large part of it.
 */
final class SameHadith {

    /** Words that follow each other and are shared by more hadiths than this do not count. */
    private static final int COMMON = 30;

    /** A hadith with fewer threes of words than this is not looked for. */
    private static final int FEWEST = 5;

    /** A hadith with no more threes of words than this is short. */
    private static final int SHORT = 12;

    /** The share a short hadith needs. */
    private static final double SHARE_OF_SHORT = 0.8;

    /** The share the others need. */
    private static final double SHARE = 0.6;

    /** Three words → the explained hadiths that hold them. */
    private final Map<String, List<Integer>> holders = new HashMap<>();

    /** An explained hadith → how many of its threes of words count. */
    private final Map<Integer, Integer> sizes = new HashMap<>();

    /**
     * Reads the explained hadiths.
     *
     * @param explained key → its text, as {@link SearchWords#plain} gives it
     */
    SameHadith(Map<Integer, String> explained) {
        explained.forEach((id, text) -> threes(text).forEach(t -> holders.computeIfAbsent(t, k -> new ArrayList<>()).add(id)));
        holders.values().removeIf(ids -> ids.size() > COMMON);
        holders.values().forEach(ids -> ids.forEach(id -> sizes.merge(id, 1, Integer::sum)));
    }

    /**
     * The explained hadiths a text holds.
     *
     * @param text the text, as {@link SearchWords#plain} gives it
     * @return their keys, the nearest first
     */
    List<Integer> in(String text) {
        Map<Integer, Integer> shared = new HashMap<>();
        for (String t : threes(text)) {
            holders.getOrDefault(t, List.of()).forEach(id -> shared.merge(id, 1, Integer::sum));
        }
        Map<Integer, Double> near = new HashMap<>();
        shared.forEach((id, count) -> {
            int size = sizes.get(id);
            double share = (double) count / size;
            if (size >= FEWEST && share >= (size > SHORT ? SHARE : SHARE_OF_SHORT)) {
                near.put(id, share);
            }
        });
        return near.entrySet().stream()
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).toList();
    }

    /**
     * Every three words of a text that follow each other, once each.
     *
     * @param text the tidied text
     * @return the threes
     */
    private static Set<String> threes(String text) {
        String[] words = text.strip().split(" ");
        Set<String> threes = new HashSet<>();
        for (int i = 0; i + 2 < words.length; i++) {
            threes.add(words[i] + " " + words[i + 1] + " " + words[i + 2]);
        }
        return threes;
    }
}
