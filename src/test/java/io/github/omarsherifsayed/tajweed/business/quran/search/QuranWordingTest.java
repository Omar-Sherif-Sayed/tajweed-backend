package io.github.omarsherifsayed.tajweed.business.quran.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Proves {@link QuranWording} on the real texts (no database): built from Tanzil's «Simple (Clean)», it flags the
 * adhkar of «حصن المسلم» that are said in the Quran's own words without ﴿ ﴾ — the same 62 adhkar an independent
 * implementation of the rule found (2026-12-09) — and leaves the others, whose tashkeel a reader may hide.
 */
class QuranWordingTest {

    /** The adhkar of the book an independent scan flagged: four words in a row of one ayah, outside ﴿ ﴾. */
    private static final List<Integer> FLAGGED = List.of(2, 13, 15, 17, 23, 25, 29, 30, 32, 52, 58, 63, 64, 65, 67, 68,
            69, 72, 75, 77, 79, 80, 82, 83, 85, 86, 90, 92, 93, 97, 109, 112, 122, 123, 124, 128, 129, 130, 138, 143,
            151, 152, 153, 154, 165, 168, 193, 196, 203, 206, 209, 216, 217, 236, 237, 245, 247, 249, 250, 255, 262,
            264);

    /** A footnote mark of the book. */
    private static final Pattern MARK = Pattern.compile("⟦(\\d+):(\\d+)⟧");

    /** The runs, built once. */
    private static QuranWording wording;

    /**
     * Builds the runs from the search text.
     */
    @BeforeAll
    static void build() {
        wording = new QuranWording(SearchTestFiles.ayahs("content/tanzil/quran-simple-clean.txt").stream()
                .map(a -> a[1]).toList());
    }

    @Test
    @DisplayName("The adhkar said in the Quran's words are flagged: «حسبنا الله ونعم الوكيل», the dua of Dhu al-Nun")
    void flagsQuranWords() {
        // given — dhikr 128 and 124 as printed, and a sentence with no four Quran words in a row
        String hasbuna = "«حَسْبُنا اللَّهُ وَنِعْمَ الْوَكِيلُ»⟦104:1⟧.";
        String dhulNun = "«لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظّالِمِينَ»";
        String other = "«الْحَمْدُ للَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا، وَإِلَيْهِ النُّشُورُ»⟦13:2⟧.";
        // when / then
        assertThat(wording.holds(hasbuna)).isTrue();
        assertThat(wording.holds(dhulNun)).isTrue();
        assertThat(wording.holds(other)).isFalse();
        assertThat(wording.holds(null)).isFalse();
    }

    @Test
    @DisplayName("Words inside ﴿ ﴾, ( ) or { } are not looked at — the clients keep their tashkeel anyway")
    void skipsBrackets() {
        // given
        String marked = "قال تعالى: ﴿حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ﴾ وَ(حَسْبُنَا اللَّهُ وَنِعْمَ الْوَكِيلُ)";
        // when / then
        assertThat(wording.holds(marked)).isFalse();
    }

    @Test
    @DisplayName("In the whole book, exactly the 62 adhkar of the independent scan are flagged")
    void matchesTheIndependentScan() {
        // given
        JsonNode book = JsonMapper.builder().build()
                .readTree(SearchTestFiles.read("content/hisn-almuslim/hisn-almuslim.json"));
        Map<String, String> footnotes = new HashMap<>();
        book.get("footnotes").forEach(f -> footnotes.put(f.get("page").asInt() + ":" + f.get("marker").asInt(),
                f.get("text").asString()));
        // when
        List<Integer> flagged = new ArrayList<>();
        for (JsonNode item : book.get("items")) {
            String text = item.get("text").asString();
            boolean holds = wording.holds(text);
            Matcher m = MARK.matcher(text);
            while (!holds && m.find()) {
                holds = wording.holds(footnotes.get(m.group(1) + ":" + m.group(2)));
            }
            if (holds) {
                flagged.add(item.get("number").asInt());
            }
        }
        // then
        assertThat(flagged).isEqualTo(FLAGGED);
    }
}
