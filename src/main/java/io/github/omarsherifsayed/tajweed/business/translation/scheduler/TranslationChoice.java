package io.github.omarsherifsayed.tajweed.business.translation.scheduler;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A chosen translation, as {@value #FILE} lists it — from one of two sources, each shown with its own source (the
 * author, 2026-12-18): the Quran Foundation (the agent's choice on the author's request, 2026-11-29, approved on
 * 2026-12-01 — tajweed-docs {@code docs/data-sources/candidates-2026-11-27.md} §1.1) and QuranEnc (IslamHouse's answer
 * of 2026-12-15 — tajweed-docs {@code docs/plan/translations-quranenc-plan.md}).
 *
 * @param id          our id: the Quran Foundation's resource id for its rows, from 5001 for QuranEnc's
 * @param provider    {@value #QURAN_FOUNDATION} or {@value #QURANENC}
 * @param sourceKey   the source's own id: the Quran Foundation's resource id, or QuranEnc's key
 * @param language    the interface language it serves
 * @param sortOrder   its place in a fixed order
 * @param name        its name, used until the source gives one
 * @param translator  the translator, used until the source gives one
 * @param quranEncKey its key on QuranEnc (for a Quran Foundation row: the QuranEnc page that reviewed it), or
 *                    {@code null}
 */
public record TranslationChoice(int id, String provider, String sourceKey, String language, int sortOrder, String name,
                                String translator, String quranEncKey) {

    /** The list. */
    public static final String FILE = "content/reviewed/translations.csv";

    /** The provider value of a translation kept through the Quran Foundation's Content Sync. */
    public static final String QURAN_FOUNDATION = "QURAN_FOUNDATION";

    /** The provider value of a translation kept from QuranEnc's API. */
    public static final String QURANENC = "QURANENC";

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
                if (p.length != 8) {
                    throw new IllegalStateException(FILE + ": 8 columns expected in «" + line.strip() + "»");
                }
                list.add(new TranslationChoice(Integer.parseInt(p[0].strip()), p[1].strip(), p[2].strip(),
                        p[3].strip(), Integer.parseInt(p[4].strip()), p[5].strip(), p[6].strip(),
                        p[7].isBlank() ? null : p[7].strip()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("cannot read " + FILE, e);
        }
        return list;
    }

    /**
     * The chosen translations of one provider, in the file's order.
     *
     * @param provider {@value #QURAN_FOUNDATION} or {@value #QURANENC}
     * @return the list
     */
    public static List<TranslationChoice> of(String provider) {
        return all().stream().filter(c -> c.provider().equals(provider)).toList();
    }
}
