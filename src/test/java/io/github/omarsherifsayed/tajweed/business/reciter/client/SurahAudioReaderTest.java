package io.github.omarsherifsayed.tajweed.business.reciter.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Proves the reading of an MP3 file with the real ffmpeg, from a small local server (no network): two seconds of a tone,
 * then two of silence. Skipped where ffmpeg is not installed ({@code FFMPEG_PATH}, or the {@code PATH}); CI installs it.
 */
class SurahAudioReaderTest {

    /** The program. */
    private static final String FFMPEG = Optional.ofNullable(System.getenv("FFMPEG_PATH")).orElse("ffmpeg");

    /** The reader under test. */
    private static final SurahAudioReader READER = new SurahAudioReader(properties(FFMPEG));

    /** The local server. */
    private static HttpServer server;

    /** Its base address. */
    private static String base;

    /** The size of the file it serves. */
    private static long size;

    /**
     * Makes the file and serves it whole at {@code /whole.mp3} and cut short at {@code /broken.mp3}; {@code /page.mp3} is
     * not sound, and {@code /hanging.mp3} stops half way without closing.
     *
     * @param folder where the file is made
     * @throws Exception if it cannot be made
     */
    @BeforeAll
    static void start(@TempDir Path folder) throws Exception {
        assumeTrue(READER.isAvailable(), "ffmpeg is not installed");
        Path mp3 = folder.resolve("tone.mp3");
        int exit = new ProcessBuilder(FFMPEG, "-loglevel", "error", "-f", "lavfi", "-i",
                "aevalsrc=0.5*sin(2*PI*440*t)*lt(t\\,2):s=44100:d=4", "-b:a", "64k", mp3.toString())
                .inheritIO().start().waitFor();
        assertThat(exit).isZero();
        byte[] file = Files.readAllBytes(mp3);
        size = file.length;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/whole.mp3", e -> {
            e.getResponseHeaders().add("ETag", "\"one\"");
            if ("\"one\"".equals(e.getRequestHeaders().getFirst("If-None-Match"))) {
                e.sendResponseHeaders(304, -1);
            } else {
                e.sendResponseHeaders(200, file.length);
                e.getResponseBody().write(file);
            }
            e.close();
        });
        server.createContext("/broken.mp3", e -> {
            e.sendResponseHeaders(200, file.length);
            e.getResponseBody().write(file, 0, file.length / 2);
            e.getResponseBody().flush();
            e.close();
        });
        server.createContext("/hanging.mp3", e -> {
            e.sendResponseHeaders(200, file.length);
            e.getResponseBody().write(file, 0, file.length / 2);
            e.getResponseBody().flush();
        });
        server.createContext("/page.mp3", e -> {
            byte[] page = "<html>not sound</html>".getBytes();
            e.sendResponseHeaders(200, page.length);
            e.getResponseBody().write(page);
            e.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    /** Stops the local server. */
    @AfterAll
    static void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("The tone is loud, the silence is silent, the duration and the file's identity are kept")
    void measures() throws Exception {
        SurahLoudness loudness = READER.read(base + "/whole.mp3", null, null).orElseThrow();
        assertThat(loudness.durationMs()).isBetween(3_950, 4_100);
        assertThat(loudness.stepMs()).isEqualTo((short) 100);
        assertThat(loudness.peaks().length).isBetween(40, 41);
        assertThat(loudness.peaks()[10] & 0xff).isBetween(115, 140);
        assertThat(loudness.peaks()[30] & 0xff).isLessThan(3);
        assertThat(loudness.length()).isEqualTo(size);
        assertThat(loudness.etag()).isEqualTo("\"one\"");
    }

    @Test
    @DisplayName("A file that has not changed is not read again")
    void skipsTheSameFile() throws Exception {
        assertThat(READER.read(base + "/whole.mp3", size, "\"one\"")).isEmpty();
    }

    @Test
    @DisplayName("Half a file, something that is not sound, and a missing file are failures, never a short surah")
    void refusesBrokenFiles() {
        assertThatThrownBy(() -> READER.read(base + "/broken.mp3", null, null)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> READER.read(base + "/page.mp3", null, null)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> READER.read(base + "/missing.mp3", null, null)).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("A file that stops arriving is given up soon, long before the time limit")
    void givesUpAHangingFile() {
        long started = System.nanoTime();
        assertThatThrownBy(() -> READER.read(base + "/hanging.mp3", null, null))
                .isInstanceOf(IOException.class).hasMessageContaining("stopped arriving");
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(10));
    }

    @Test
    @DisplayName("Without ffmpeg the reader says so")
    void knowsWhenFfmpegIsMissing() {
        assertThat(new SurahAudioReader(properties("no-such-program-here")).isAvailable()).isFalse();
    }

    /**
     * Settings with a program.
     *
     * @param ffmpeg the program
     * @return the settings
     */
    private static WaveformProperties properties(String ffmpeg) {
        return new WaveformProperties(true, ffmpeg, Duration.ofSeconds(30), Duration.ofSeconds(1),
                Duration.ofHours(1), Duration.ofDays(30), 5, 1);
    }
}
