package io.github.omarsherifsayed.tajweed.general.content;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import tools.jackson.databind.JsonNode;

/**
 * Reading the content files of {@code src/main/resources/content/} for the migrations — one place, so that no
 * migration depends on another (the squash of 2026-12-01). Every file a migration writes from is read here and its
 * SHA-256 compared with a recorded value before a single row is written ({@code AGENTS.md} §6.2 of the documentation
 * repository).
 */
public final class ContentFiles {

    /** Not instantiated. */
    private ContentFiles() {
    }

    /**
     * Reads a content file and verifies its SHA-256.
     *
     * @param path   the file's path on the class path, e.g. {@code content/tanzil/quran-uthmani.txt}
     * @param sha256 the recorded checksum
     * @return the file's bytes, unchanged
     * @throws IOException           if the file cannot be read
     * @throws IllegalStateException if the file is missing or its checksum differs
     */
    public static byte[] read(String path, String sha256) throws IOException {
        byte[] bytes = readUnverified(path);
        String actual = sha256(bytes);
        check(actual.equals(sha256), "checksum of " + path + " is " + actual + ", expected " + sha256);
        return bytes;
    }

    /**
     * Reads a verified content file as UTF-8 text.
     *
     * @param path   the file
     * @param sha256 its recorded checksum
     * @return its content
     * @throws IOException if it cannot be read
     */
    public static String text(String path, String sha256) throws IOException {
        return new String(read(path, sha256), StandardCharsets.UTF_8);
    }

    /**
     * Reads a content file without a checksum — only for a file whose checksum is checked by the caller (a manifest).
     *
     * @param path the file's path on the class path
     * @return its bytes
     * @throws IOException           if it cannot be read
     * @throws IllegalStateException if it is missing
     */
    public static byte[] readUnverified(String path) throws IOException {
        try (InputStream in = ContentFiles.class.getClassLoader().getResourceAsStream(path)) {
            check(in != null, "missing content file " + path);
            return in.readAllBytes();
        }
    }

    /**
     * The files of a zip, by name, as stored — for the timing files packed one zip per moshaf.
     *
     * @param zip the zip's bytes
     * @return entry name → its bytes, in the zip's order
     * @throws IOException if the zip cannot be read
     */
    public static Map<String, byte[]> unzip(byte[] zip) throws IOException {
        Map<String, byte[]> files = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip), StandardCharsets.UTF_8)) {
            for (ZipEntry e = in.getNextEntry(); e != null; e = in.getNextEntry()) {
                check(!e.isDirectory() && files.put(e.getName(), in.readAllBytes()) == null, "one file per name: "
                        + e.getName());
            }
        }
        return files;
    }

    /**
     * The SHA-256 of some bytes.
     *
     * @param bytes the bytes
     * @return 64 lower-case hexadecimal digits
     */
    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /**
     * A manifest of checksums: {@code <sha256>  <path>} per line, as written by {@code sha256sum}.
     *
     * @param text the manifest's content
     * @return path → SHA-256
     */
    public static Map<String, String> manifest(String text) {
        Map<String, String> map = new LinkedHashMap<>();
        for (String line : text.split("\n")) {
            if (!line.isBlank() && !line.startsWith("#")) {
                String[] p = line.strip().split("\\s+", 2);
                check(p.length == 2 && p[0].matches("[0-9a-f]{64}"), "a manifest line: " + line);
                check(map.put(p[1], p[0]) == null, "one line per path in a manifest: " + p[1]);
            }
        }
        return map;
    }

    /**
     * The rows of one of our CSV files: comment lines ({@code #}) and empty lines skipped, the header (the first other
     * line) skipped. Values hold no comma.
     *
     * @param text    the file's content
     * @param columns how many columns each row must have
     * @return the rows
     */
    public static List<String[]> csv(String text, int columns) {
        List<String[]> rows = new ArrayList<>();
        boolean header = true;
        for (String line : text.split("\n")) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            if (header) {
                header = false;
                continue;
            }
            String[] r = line.split(",", -1);
            check(r.length == columns, "a row of " + columns + " columns: " + line);
            rows.add(r);
        }
        return rows;
    }

    /**
     * A list written with {@code ;} between its items.
     *
     * @param value the value, possibly empty
     * @return the items, without blanks
     */
    public static List<String> split(String value) {
        List<String> list = new ArrayList<>();
        for (String s : value.split(";")) {
            if (!s.isBlank()) {
                list.add(s.strip());
            }
        }
        return list;
    }

    /**
     * The entries of a JSON array, by their {@code id}.
     *
     * @param array the array
     * @return id → entry
     */
    public static Map<Integer, JsonNode> byId(JsonNode array) {
        Map<Integer, JsonNode> map = new HashMap<>();
        for (JsonNode n : array) {
            map.put(n.get("id").asInt(), n);
        }
        return map;
    }

    /**
     * Stops a migration when a condition does not hold.
     *
     * @param condition what must be true
     * @param what      what was being checked
     * @throws IllegalStateException if the condition is false — the migration is rolled back
     */
    public static void check(boolean condition, String what) {
        if (!condition) {
            throw new IllegalStateException("Content import stopped — check failed: " + what);
        }
    }
}
