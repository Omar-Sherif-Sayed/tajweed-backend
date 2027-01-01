package db.migration.support;

import io.github.omarsherifsayed.tajweed.general.content.ContentFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * The files of the reciter and radio catalogues, read by the repeatable migrations {@code R__01_Reciters} and
 * {@code R__02_Radios}. Their SHA-256 values are kept in one manifest, {@value #MANIFEST}, written by
 * {@code ./gradlew catalogueSums}: a file that differs from the manifest stops the migration, and a change to the
 * manifest — a reviewed change to a catalogue — makes Flyway run both migrations again (the author's decision of
 * 2026-12-01: adding a reciter is a row in a file, not a new migration).
 */
public final class Catalogue {

    /** The SHA-256 of every catalogue file. */
    public static final String MANIFEST = "content/reviewed/catalogue.sha256";

    /** The catalogue files as they are recorded in {@code content_source}. */
    public static final String SOURCES = "content/reviewed/catalogue-sources.csv";

    /** The manifest's bytes, for the migrations' checksum. */
    private final byte[] manifestBytes;

    /** Path → SHA-256. */
    private final Map<String, String> sums;

    /**
     * Reads the manifest.
     *
     * @throws IOException if it cannot be read
     */
    public Catalogue() throws IOException {
        this.manifestBytes = ContentFiles.readUnverified(MANIFEST);
        this.sums = ContentFiles.manifest(new String(manifestBytes, StandardCharsets.UTF_8));
    }

    /**
     * Reads a catalogue file and verifies it against the manifest.
     *
     * @param path the file
     * @return its bytes
     * @throws IOException if it cannot be read
     */
    public byte[] read(String path) throws IOException {
        String sha = sums.get(path);
        ContentFiles.check(sha != null, path + " is in " + MANIFEST + " (run ./gradlew catalogueSums)");
        return ContentFiles.read(path, sha);
    }

    /**
     * Reads a catalogue file as UTF-8 text, verified against the manifest.
     *
     * @param path the file
     * @return its content
     * @throws IOException if it cannot be read
     */
    public String text(String path) throws IOException {
        return new String(read(path), StandardCharsets.UTF_8);
    }

    /**
     * The checksum Flyway keeps for a repeatable migration: the manifest's CRC-32 mixed with the migration's own
     * version, so that a change to a catalogue file or to the migration's code runs it again.
     *
     * @param codeVersion the migration's version, raised when its code changes what it writes
     * @return the checksum
     */
    public int checksum(int codeVersion) {
        CRC32 crc = new CRC32();
        crc.update(manifestBytes);
        return (int) crc.getValue() * 31 + codeVersion;
    }

    /**
     * Records (inserts or updates, by code) the catalogue files of one migration in {@code content_source}, with the
     * SHA-256 of the manifest.
     *
     * @param connection the migration's connection
     * @param migration  {@code RECITERS} or {@code RADIOS} — the first column of {@value #SOURCES}
     * @throws IOException  if a file cannot be read
     * @throws SQLException if a row is refused
     */
    public void recordSources(Connection connection, String migration) throws IOException, SQLException {
        List<String[]> rows = ContentFiles.csv(text(SOURCES), 7);
        String sql = "insert into content_source (code, name, resource_path, sha256, licence, source_url, obtained_on) "
                + "values (?, ?, ?, ?, ?, ?, ?) on conflict (code) do update set name = excluded.name, "
                + "resource_path = excluded.resource_path, sha256 = excluded.sha256, licence = excluded.licence, "
                + "source_url = excluded.source_url, obtained_on = excluded.obtained_on, updated_at = now() "
                + "where (content_source.name, content_source.resource_path, content_source.sha256, content_source.licence, "
                + "content_source.source_url, content_source.obtained_on) is distinct from (excluded.name, "
                + "excluded.resource_path, excluded.sha256, excluded.licence, excluded.source_url, excluded.obtained_on)";
        int recorded = 0;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (String[] r : rows) {
                if (!r[0].equals(migration)) {
                    continue;
                }
                String sha = sums.get(r[2]);
                ContentFiles.check(sha != null, r[2] + " of " + SOURCES + " is in " + MANIFEST);
                ps.setString(1, r[1]);
                ps.setString(2, r[6]);
                ps.setString(3, r[2]);
                ps.setString(4, sha);
                ps.setString(5, r[4]);
                ps.setString(6, r[5]);
                ps.setDate(7, Date.valueOf(LocalDate.parse(r[3])));
                ps.addBatch();
                recorded++;
            }
            ps.executeBatch();
        }
        ContentFiles.check(recorded > 0, "the sources of " + migration + " in " + SOURCES);
    }
}
