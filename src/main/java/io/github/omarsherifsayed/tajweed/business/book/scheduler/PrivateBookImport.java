package io.github.omarsherifsayed.tajweed.business.book.scheduler;

import io.github.omarsherifsayed.tajweed.business.book.content.BookContent;
import io.github.omarsherifsayed.tajweed.business.book.content.BookContent.Book;
import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads «تفسير أسماء الله الحسنى» by al-Zajjaj, the part of «شأن الدعاء» by al-Khattabi that explains the Names (F39),
 * «الأذكار» by al-Nawawi, «الكلم الطيب» by Ibn Taymiyyah and «عمل اليوم والليلة» by al-Nasa'i, by Ibn al-Sunni and «الوابل الصيب» by Ibn al-Qayyim (F12), «الدعوات الكبير» by al-Bayhaqi and «الدعاء» by al-Tabarani (F23), «الطب النبوي» by Ibn
 * al-Qayyim (F38), «فضائل القرآن» by al-Nasa'i and by Ibn Kathir and «التبيان في آداب حملة القرآن» by al-Nawawi (F29), and the books of knowledge on death and the hereafter (F54, 2026-12-29) — «البعث
 * والنشور» by al-Bayhaqi, «التذكرة» by al-Qurtubi, «حادي الأرواح» by Ibn al-Qayyim, «التخويف من النار» and «أهوال القبور» by Ibn Rajab — from the private folder {@link PrivateBookProperties#folder()} into the tables of the duas (the author, 2026-12-26: never one source). No line of their text is in the repository: only their titles, counts and checksums are here.
 *
 * <p>The texts are those of the OpenITI corpus (doi.org/10.5281/zenodo.17767721, CC BY-NC-SA 4.0), from al-Maktaba al-Shamela, but «الجبر والمقابلة» by al-Khwarizmi (F51, 2026-12-30), which is from Wikisource, and «المقدمة الجزرية» (F6, 2027-01-02), written from the pages of Dr Ayman Suwaid's fourth print; the editor's notes and numbers
 * are left out, the ayahs are shown from the Tanzil text, and each slip corrected is written inside its file
 * ({@code tajweed-docs/docs/plan/many-books-plan.md}). Each file is read after its SHA-256 and checked as the other books are; a
 * book is whole or absent, and one already there with the same checksum is not read again.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PrivateBookImport {

    /** What allows the texts to be used, and what was left out of them. */
    private static final String LICENCE =
            "OpenITI corpus 2025.1.9, CC BY-NC-SA 4.0; without the editor's notes, the ayahs from Tanzil";

    /** The same for a book that is on Wikisource, its text corrected after the scanned pages of its edition. */
    private static final String WIKISOURCE = "Arabic Wikisource, CC BY-SA 4.0; corrected after the scanned edition";

    /** The same for «المقدمة الجزرية», written from the pages of Dr Ayman Suwaid's fourth print, whose imprint permits it (the author, 2027-01-02). */
    private static final String SUWAID =
            "Dr Ayman Suwaid's 4th print (1427/2006): any Muslim may print it; without the editor's notes";

    /**
     * A private book.
     *
     * @param code  its code
     * @param book  its file and what it must hold
     * @param names how many Names it explains, 0 for another book
     */
    record PrivateBook(String code, Book book, int names) {
    }

    /** The books, in the order they are shown. */
    static final List<PrivateBook> BOOKS = List.of(
            new PrivateBook("ASMA_ZAJJAJ", new Book("names-zajjaj.json",
                    "6e3afd688acb813d4ba5083d164e1185d57482213d72ee92e2d5aed04c0a1414", 98, 276, 0, 44, 0), 99),
            new PrivateBook("ASMA_KHATTABI", new Book("names-khattabi.json",
                    "b288dd7f61249645b823063368192559eb2f337adeaa2ee2e783f1b7358ee817", 94, 280, 0, 113, 0), 100),
            new PrivateBook("ADHKAR_NAWAWI", new Book("adhkar-nawawi.json",
                    "aa7b8b869afb7e5355bed6754c5cd5dd168c1a70e82172a6a178654112b907ee", 359, 1507, 0, 298, 0), 0),
            new PrivateBook("TIBB_NABAWI", new Book("tibb-nabawi.json",
                    "2511f09d5231bd875b3858e8fa12c52aae2f246fb27f6edd2fea697f7225abbd", 195, 484, 0, 115, 0), 0),
            new PrivateBook("FADAIL_QURAN", new Book("fadail-quran.json",
                    "f097aef3d9d5f7ec69463dbdb2d49e3ea6306a9d97603ef156e906dec99b0e79", 31, 238, 0, 103, 0), 0),
            new PrivateBook("KALIM_TAYYIB", new Book("kalim-tayyib.json",
                    "193b836d9968efc6a0387ac94c949026264ee2b74c6176f2957f7aed330ef692", 63, 263, 0, 51, 0), 0),
            new PrivateBook("DAWAT_KABIR", new Book("dawat-kabir.json",
                    "0dc53b1e853b732663fa802f759e442f0ed809532d0d2dd7dff909102edb72a8", 138, 675, 0, 41, 0), 0),
            new PrivateBook("FADAIL_NASAI", new Book("fadail-nasai.json",
                    "f683dea19f429dfc68e9455c75c24d63cc8c9e945d72192fa2aa9221cd500df0", 62, 126, 0, 18, 0), 0),
            new PrivateBook("YAWM_NASAI", new Book("yawm-nasai.json",
                    "521371db9309c53bc4cdadddeb4d314cf1ec4dcd7831f5194d2b8d59c2a20591", 380, 1175, 0, 71, 0), 0),
            new PrivateBook("YAWM_SUNNI", new Book("yawm-sunni.json",
                    "ba7940c301f4077f3b4ec84a987b9fc3efd3a7107e002c1886c775a284645534", 700, 772, 0, 63, 0), 0),
            new PrivateBook("WABIL_SAYYIB", new Book("wabil-sayyib.json",
                    "4d15a9410b60055db7ca501befe5b433a5dddd0631ebc8a34008b1ba8e1aaad5", 160, 1033, 0, 142, 0), 0),
            new PrivateBook("DUA_TABARANI", new Book("dua-tabarani.json",
                    "1f524160e7bd9f5a042224344c1554732589606c0ae7bf4db57bf4292d3ad8b6", 346, 2251, 0, 303, 0), 0),
            new PrivateBook("TIBYAN_NAWAWI", new Book("tibyan-nawawi.json",
                    "6ebb92e6e1c1e4abac5a39f6675699205b5f63466b4b8b4693ffb82a8ab4c82b", 122, 238, 0, 117, 0), 0),
            new PrivateBook("BATH_NUSHUR", new Book("bath-nushur.json",
                    "f141239e9f55c7513dfcf38f87a634ccec6694ab32c390b6a9d8eeea62a0a96b", 74, 3014, 0, 841, 0), 0),
            new PrivateBook("TADHKIRA", new Book("tadhkira.json",
                    "c61561a20e06f0af4f0a77b82b3f9195f1c7c5d49c85423b6dd67dbb4eab3b7f", 296, 6144, 0, 1282, 0), 0),
            new PrivateBook("HADI_ARWAH", new Book("hadi-arwah.json",
                    "2f9f46997da47ef40d677a92dbfd28c458f98517e671171457295b189560002a", 137, 1084, 0, 571, 0), 0),
            new PrivateBook("TAKHWIF_NAR", new Book("takhwif-nar.json",
                    "f8cad84fd76de1abc4364824cba3aee93fe6c71ded8ae2a364e92a2f23836e0c", 86, 1870, 0, 471, 0), 0),
            new PrivateBook("AHWAL_QUBUR", new Book("ahwal-qubur.json",
                    "b87fc737e56322f0f4269edf8b65fde98e89beec16b52292834e2d7b6a168b16", 30, 985, 0, 90, 0), 0),
            new PrivateBook("SIRA_IBN_HISHAM", new Book("sira-ibn-hisham.json",
                    "300a48b7eeeebd2e5f8383c15dda05a4b56b22868b2e5da0f46150afa8167d32", 264, 5844, 0, 875, 0), 0),
            new PrivateBook("ZAD_MAAD", new Book("zad-maad.json",
                    "231b60b45ed1db7bd365076151154142ea47ad0f9a349d6ee100d5ac7eefacf5", 1037, 10149, 0, 1012, 0), 0),
            new PrivateBook("QISAS_ANBIYA", new Book("qisas-anbiya.json",
                    "c3763c02bf122a9571ca18e993449901b198d3370a2bf1042ffb446e648457fd", 86, 1177, 0, 867, 0), 0),
            new PrivateBook("TARIKH_KHULAFA", new Book("tarikh-khulafa.json",
                    "6852253d330614ab674970dd2c2498e14bcd46af56313a4a2d857d18da1dc322", 154, 2953, 0, 103, 0), 0),
            new PrivateBook("SIWAN_HIKMA", new Book("sel-siwan.json",
                    "62e101072a1136c5f69d038c49e475ad6553595aa3c1a01ce6f04c4da5ed37e0", 7, 44, 0, 1, 0), 0),
            new PrivateBook("UDABA_YAQUT", new Book("sel-udaba.json",
                    "fddb042e49bbd1c8027f8ffcfad5a56bd616c5779d7ebea84b3adfbc2a8c0e72", 3, 94, 0, 0, 0), 0),
            new PrivateBook("HUKAMA_QIFTI", new Book("sel-qifti.json",
                    "3fba6cfe757905ffcdce4285f5dc50e81776871e883ea5460f2e8dca1586ae8d", 12, 20, 0, 0, 0), 0),
            new PrivateBook("MUJIB_MARRAKUSHI", new Book("sel-mujib.json",
                    "72bdfe38ba61996b82c747213269b83226f2f1d98728e0f662c347088df39251", 2, 11, 0, 0, 0), 0),
            new PrivateBook("UYUN_ANBA", new Book("sel-uyun.json",
                    "d4f76302995948ddf82eb23edfb5d1df88470ce01395ee05e7c0f3e8c32fe773", 10, 770, 0, 0, 0), 0),
            new PrivateBook("WAFAYAT_AYAN", new Book("sel-wafayat.json",
                    "14db38d096f7434783cd78d5112608db67093b48e83f4e9cc7d32fec05223951", 7, 89, 0, 2, 0), 0),
            new PrivateBook("SIYAR_NUBALA", new Book("sel-siyar.json",
                    "e135dd013d7e5e144bb612118026c15f067fe6f655923f5eee68b4d74cee202c", 34, 836, 0, 10, 0), 0),
            new PrivateBook("TARIKH_ISLAM", new Book("sel-tarikh.json",
                    "97c9712911b0fe79e2506c89f0d4eaaf5b8ab8fd20b82d7996569b5f04e96142", 3, 35, 0, 0, 0), 0),
            new PrivateBook("WAFI_SAFADI", new Book("sel-safadi.json",
                    "a2c24e67b7a0c01f23c31c3e5a6bcf024d04ac743bce8bc3ba9d5dffaa4ff1d1", 12, 97, 0, 2, 0), 0),
            new PrivateBook("FAWAT_WAFAYAT", new Book("sel-fawat.json",
                    "1d56dde63d1f258f821955fedda54ab3e72affee4a425dfc69a9504301885ef9", 3, 14, 0, 0, 0), 0),
            new PrivateBook("IHATA_GHARNATA", new Book("sel-ihata.json",
                    "6cf7b7da1af8d612a330c566ac11985ef873e24c58aa3b6caf2c2f11bf6824a3", 2, 13, 0, 0, 0), 0),
            new PrivateBook("DURAR_KAMINA", new Book("sel-durar.json",
                    "1905f7c58422711fe9848b6ec980c8346ece563bd075e63dace1f9bcb236abb9", 2, 2, 0, 0, 0), 0),
            new PrivateBook("INBA_GHUMR", new Book("sel-inba.json",
                    "11bce6bed023d4647e4c3209dc1b37fc3b32f9e0b5d2f999c4e10c303f656ad5", 2, 2, 0, 0, 0), 0),
            new PrivateBook("HUSN_MUHADARA", new Book("sel-husn.json",
                    "2e155c4ad93132665cd491818715d495754490f7f1b9d5172d53f06a319f2a77", 5, 5, 0, 0, 0), 0),
            new PrivateBook("JABR_KHWARIZMI", new Book("jabr-khwarizmi.json",
                    "b0f93bde4058924a4d635390a230e0c6d283f57528a36aef7185cd2fe5c5aa2b", 17, 241, 0, 0, 0), 0),
            new PrivateBook("NUZHAT_IDRISI", new Book("nuzhat-idrisi.json",
                    "3f87ae1c4370eeebaa32971f8a8c5281ebd41b3d23fe1a7e88903f46c9c2d097", 71, 2795, 0, 0, 0), 0),
            new PrivateBook("MANAZIR_HAYTHAM", new Book("manazir-haytham.json",
                    "59a7888ee4b4b7e9466660950f5ea5f5fbd54c1146894dc9e716de71018774d5", 39, 1442, 0, 0, 0), 0),
            new PrivateBook("BULDAN_YAQUT", new Book("buldan-yaqut.json",
                    "5d7a8c775e8cfac4e88d68fa35b596b5785ac9f425a27b895a6fb44da02e04bd", 84, 530, 0, 19, 0), 0),
            new PrivateBook("TASHRIH_NAFIS", new Book("tashrih-nafis.json",
                    "5d2de7c8ec3eafb8d3305a78b32a3770cc1ae0e8b3034e7596a29372ed8bc008", 95, 1575, 0, 0, 0), 0),
            new PrivateBook("JAMI_ULUM", new Book("jami-ulum.json",
                    "50f15d8adb4d828aea655e72570d628ab6b512f1600e5dd1a9379d644882b3ff", 51, 3673, 0, 742, 0), 0),
            new PrivateBook("KABAIR_DHAHABI", new Book("kabair-dhahabi.json",
                    "c0403b1fd66dbac418101b91e47cd931be337e9f734cb5bc0d9978f85054c447", 78, 732, 0, 145, 0), 0),
            new PrivateBook("ITIQAD_BAYHAQI", new Book("itiqad-bayhaqi.json",
                    "42e3bc3e58b08baa41b8a963c006722df8fb195c0d89e633d5f66bf96b243e4c", 41, 1149, 0, 429, 0), 0),
            new PrivateBook("ISABA_IBN_HAJAR", new Book("isaba-ibn-hajar.json",
                    "d00996d964210c4a5464d91c741e4ea465729c7cdc452e1880c8329be073df89", 523, 3870, 0, 54, 0), 0),
            new PrivateBook("LUBAB_SUYUTI", new Book("lubab-suyuti.json",
                    "59348e6769bfe9a96df00e14e798c1f5fc436a868c8e6df750f349ca8f98b4a8", 103, 993, 0, 1497, 0), 0),
            new PrivateBook("ASBAB_WAHIDI", new Book("asbab-wahidi.json",
                    "eee180807d583a0240caad5fbea487ea3a47f35f04b3233146400b506ed71966", 86, 1499, 0, 1304, 0), 0),
            new PrivateBook("MADARIJ_SALIKIN", new Book("madarij-salikin.json",
                    "49f66d34766ec4e44ab81fb932595b45f731b6b171a2a8ec213bf5790f5d4d47", 601, 9534, 0, 1996, 0), 0),
            new PrivateBook("SHUAB_IMAN", new Book("shuab-iman.json",
                    "9bd76a45c6e6203e426df7bfc1603e63e7fbb21a851e229430b29e478ee62d56", 423, 12586, 0, 2028, 0), 0),
            new PrivateBook("SHAMAIL_TIRMIDHI", new Book("shamail-tirmidhi.json",
                    "c8e93df0b2b3d179bd38105bebc5b937dec3345aaf997b39b7d168f4ebc8ab25", 57, 415, 0, 14, 0), 0),
            new PrivateBook("NASHR_ASANID", new Book("nashr-asanid.json",
                    "be5e05046514be8c578945aab1343b55a9e1b3e27b61a2a4695c8d83b9411de9", 10, 19, 0, 0, 0), 0),
            new PrivateBook("GHAYAT_NIHAYA", new Book("sel-ghayat.json",
                    "2aa7949383fb821fdbc5c664f1a22371c5cdcb89c49488dfa3f95eb90166e7c2", 73, 73, 0, 0, 0), 0),
            new PrivateBook("TAHDID_DANI", new Book("tahdid-dani.json",
                    "d3c6fa2456b2e52e3b34a42525a9c6243c056a543839fcbace3792be177ddbb4", 42, 382, 0, 907, 0), 0),
            new PrivateBook("MUKTAFA_DANI", new Book("muktafa-dani.json",
                    "f7c9b88b703045bf045e803883f4ba898a05ee8601f1c428c354c58f82ae1a41", 121, 1451, 0, 4776, 0), 0),
            new PrivateBook("TAMHID_JAZARI", new Book("tamhid-jazari.json",
                    "eefe9cc5ca69fdd2bf0d83863090685c89d0add38dc5ff32256cfee60a6e246d", 68, 596, 0, 524, 0), 0),
            new PrivateBook("TUHFAT_ATFAL", new Book("tuhfat-atfal.json",
                    "74588ec391f399a449690455de8484f0ba61e7e29455b5601416cf0d2e78006e", 10, 61, 0, 0, 0), 0),
            new PrivateBook("JAZARIYYA", new Book("jazariyya.json",
                    "2c0835ce0f8e0ac7f1d3a42ecb9e3ef615b0e4ed0c12b489b060bfd8c7da284e", 16, 110, 0, 0, 0), 0));

    /** The books that were taken out of the application: a database that still holds one loses it. */
    private static final List<String> GONE = List.of("FIHRIST_NADIM", "DAW_LAMI");

    /** What stands in place of a passage that does not suit the application (the author's words, 2026-12-30). */
    private static final String HIDDEN = "[غير ظاهر لتعارضه مع سياسات الموقع]";

    /**
     * The only books that may hold it: books of science, geography and medicine, never one of the religion, whose words are shown whole or
     * not at all.
     */
    private static final List<String> HIDES = List.of("NUZHAT_IDRISI", "BULDAN_YAQUT", "TASHRIH_NAFIS");

    /** What a book's rows are deleted with, when its file was corrected or the book was taken out. */
    private static final List<String> DELETES = List.of(
            "delete from book_name_of_allah where book_id = ?",
            "delete from book_footnote where chapter_id in (select pk_id from book_chapter where book_id = ?)",
            "delete from book_footnote where item_id in (select i.pk_id from book_item i "
                    + "join book_chapter c on c.pk_id = i.chapter_id where c.book_id = ?)",
            "delete from book_quran_passage where chapter_id in (select pk_id from book_chapter where book_id = ?)",
            "delete from book_quran_passage where item_id in (select i.pk_id from book_item i "
                    + "join book_chapter c on c.pk_id = i.chapter_id where c.book_id = ?)",
            "delete from book_item where chapter_id in (select pk_id from book_chapter where book_id = ?)",
            "delete from book_chapter where book_id = ?",
            "delete from content_source where code = (select code from book where pk_id = ?)",
            "delete from book where pk_id = ?");

    /** The folder. */
    private final PrivateBookProperties properties;

    /** Writes the rows. */
    private final JdbcTemplate jdbc;

    /** Replaces a book in one transaction. */
    private final TransactionTemplate transaction;

    /**
     * Takes out the books that left the application, then reads the others once it has started, when a folder is named; before the topics
     * are gathered from them.
     */
    @Order(0)
    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        GONE.forEach(code -> transaction.executeWithoutResult(status -> remove(code)));
        if (!properties.folder().isBlank()) {
            run(Path.of(properties.folder()), BOOKS);
        }
    }

    /**
     * Reads the books that are missing or whose file was corrected. A book that fails is left as it was and told in the
     * log; the others are read.
     *
     * @param folder the folder of the files
     * @param books  the books
     */
    void run(Path folder, List<PrivateBook> books) {
        for (PrivateBook b : books) {
            List<String> stored = jdbc.queryForList("select sha256 from book where code = ?", String.class, b.code());
            if (stored.contains(b.book().sha256())) {
                continue;
            }
            try {
                byte[] bytes = Files.readAllBytes(folder.resolve(b.book().file()));
                ContentFiles.check(ContentFiles.sha256(bytes).equals(b.book().sha256()), "checksum of " + b.book().file());
                JsonNode content = JsonMapper.builder().build().readTree(bytes);
                ContentFiles.check(b.code().equals(content.get("code").asString()), "the code of " + b.book().file());
                ContentFiles.check(HIDES.contains(b.code()) || !content.toString().contains(HIDDEN), "a passage hidden in " + b.book().file());
                transaction.executeWithoutResult(status -> replace(b, content));
                log.info("Private book read: {}", b.code());
            } catch (Exception e) {
                log.error("Private book {} was not read", b.code(), e);
            }
        }
    }

    /**
     * Takes a book out with all it holds; nothing happens when it is not there.
     *
     * @param code its code
     */
    void remove(String code) {
        for (int id : jdbc.queryForList("select pk_id from book where code = ?", Integer.class, code)) {
            DELETES.forEach(sql -> jdbc.update(sql, id));
        }
    }

    /**
     * What allows a book's text to be used.
     *
     * @param code   the book's code
     * @param source where its text was taken from
     * @return the words kept beside the book
     */
    private static String licence(String code, String source) {
        if ("JAZARIYYA".equals(code)) {
            return SUWAID;
        }
        return source.contains("wikisource.org") ? WIKISOURCE : LICENCE;
    }

    /**
     * Writes a book in place of its earlier rows. A corrected book keeps its number, and with it its place among the books.
     *
     * @param b       the book
     * @param content its file
     */
    private void replace(PrivateBook b, JsonNode content) {
        int id = jdbc.queryForObject("select coalesce((select pk_id from book where code = ?), "
                + "(select max(pk_id) + 1 from book))", Integer.class, b.code());
        remove(b.code());
        jdbc.execute((Connection connection) -> {
            try {
                BookContent.verify(b.book(), content, BookContent.ayahCounts(connection));
                BookContent.verifyNames(content, b.names());
                BookContent.write(connection, id, b.book(), content,
                        licence(b.code(), content.get("source").asString()));
                BookContent.writeParts(connection, id, content);
                BookContent.writeNames(connection, id, content);
            } catch (Exception e) {
                throw new IllegalStateException("The book " + b.code() + " could not be written", e);
            }
            return null;
        });
    }
}
