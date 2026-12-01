package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A chosen translation, as {@value #FILE} lists it — the agent's choice on the author's request (2026-11-29), approved
 * on 2026-12-01: reviewed by QuranEnc where it can be, offered by the Quran Foundation, and checked on 20:5 and 48:10
 * (tajweed-docs {@code docs/data-sources/candidates-2026-11-27.md} §1.1).
 *
 * @param id          the Quran Foundation's resource id
 * @param language    the interface language it serves
 * @param sortOrder   its place in the list
 * @param translator  the translator, as shown with every text
 * @param quranEncKey its key on QuranEnc, where QuranEnc reviews it, or {@code null}
 */
public record TranslationChoice(int id, String language, int sortOrder, String translator, String quranEncKey) {

    /** The list. */
    public static final String FILE = "content/reviewed/translations.csv";

    /**
     * Its page on QuranEnc.
     *
     * @return the address, or {@code null} when QuranEnc does not review it
     */
    public String quranEncUrl() {
        return quranEncKey == null ? null : "https://quranenc.com/en/browse/" + quranEncKey;
    }

    /**
     * Every chosen translation, in the file's order.
     *
     * @return the list
     */
    public static List<TranslationChoice> all() {
        List<TranslationChoice> list = new ArrayList<>();
        try (InputStream in = TranslationChoice.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException("missing " + FILE);
            }
            boolean header = true;
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                if (line.isBlank() || line.startsWith("#")) {
                    continue;
                }
                if (header) {
                    header = false;
                    continue;
                }
                String[] p = line.strip().split(",", -1);
                list.add(new TranslationChoice(Integer.parseInt(p[0].strip()), p[1].strip(),
                        Integer.parseInt(p[2].strip()), p[3].strip(), p[4].isBlank() ? null : p[4].strip()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
        return list;
    }

    /**
     * The translation chosen for a language.
     *
     * @param language the interface language
     * @return its translation, when one was chosen
     */
    public static Optional<TranslationChoice> forLanguage(String language) {
        return all().stream().filter(c -> c.language().equals(language)).findFirst();
    }
}
