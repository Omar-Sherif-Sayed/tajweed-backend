package io.github.omarsherifsayed.tajweed.business.reciter.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Reads a surah's audio file once and gives back its loudness.
 *
 * <p>The file is asked for here, over HTTPS, and passed to <b>ffmpeg</b> — a separate program that turns MP3 into samples —
 * as it arrives; ffmpeg itself is allowed no address and no file. Nothing is written to disk.
 */
@Slf4j
@Component
public class SurahAudioReader {

    /** Runs what must happen beside the reading: feeding ffmpeg, and listening to its errors. */
    private static final Executor BESIDE = task -> Thread.ofVirtual().name("waveform-io").start(task);

    /** The most of ffmpeg's error text that is kept for the log. */
    private static final int ERROR_CHARS = 500;

    /** The settings. */
    private final WaveformProperties properties;

    /** Asks for the files. */
    private final HttpClient http;

    /** Whether ffmpeg answered, once asked; {@code null} before. */
    private Boolean available;

    /**
     * Creates the reader.
     *
     * @param properties the program and the time limit
     */
    public SurahAudioReader(WaveformProperties properties) {
        this.properties = properties;
        this.http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    /**
     * Whether ffmpeg is installed. It is asked once; installing it needs a restart of the application.
     *
     * @return {@code true} when files can be read
     */
    public synchronized boolean isAvailable() {
        if (available == null) {
            available = startsFfmpeg();
            if (!available) {
                log.warn("ffmpeg was not found as «{}»: the seek bar stays plain (README.md, FFMPEG_PATH)", properties.ffmpeg());
            }
        }
        return available;
    }

    /**
     * Reads a file, unless it is still the one already read.
     *
     * @param url         its address
     * @param knownLength the size of the file already read, or {@code null}
     * @param knownEtag   its {@code ETag}, or {@code null}
     * @return the loudness, or empty when the file has not changed
     * @throws IOException          if the file cannot be read to its end, or decoded
     * @throws InterruptedException if the application is stopping
     */
    public Optional<SurahLoudness> read(String url, Long knownLength, String knownEtag)
            throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60));
        if (knownEtag != null) {
            request.header("If-None-Match", knownEtag);
        }
        HttpResponse<InputStream> response = http.send(request.build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream file = response.body()) {
            if (response.statusCode() == 304) {
                return Optional.empty();
            }
            if (response.statusCode() != 200) {
                throw new IOException("status " + response.statusCode());
            }
            String etag = response.headers().firstValue("ETag").orElse(null);
            long size = response.headers().firstValueAsLong("Content-Length").orElse(-1);
            Long length = size < 0 ? null : size;
            if (length != null && length.equals(knownLength) && Objects.equals(etag, knownEtag)) {
                return Optional.empty();
            }
            LoudnessMeter meter = decode(file);
            if (meter.durationMs() == 0) {
                throw new IOException("no sound in the file");
            }
            return Optional.of(new SurahLoudness(length, etag, meter.durationMs(), LoudnessMeter.STEP_MS, meter.peaks()));
        }
    }

    /**
     * Passes a file through ffmpeg and measures what comes out.
     *
     * @param file the MP3 file, as it arrives
     * @return the measured loudness
     * @throws IOException          if the file breaks off, ffmpeg fails, or the time limit passes
     * @throws InterruptedException if the application is stopping
     */
    private LoudnessMeter decode(InputStream file) throws IOException, InterruptedException {
        Process ffmpeg = new ProcessBuilder(List.of(properties.ffmpeg(), "-hide_banner", "-loglevel", "error",
                "-protocol_whitelist", "pipe", "-f", "mp3", "-i", "pipe:0", "-map", "0:a:0",
                "-ac", "1", "-ar", String.valueOf(LoudnessMeter.SAMPLE_RATE), "-f", "s16le", "pipe:1")).start();
        CompletableFuture<Void> limit = CompletableFuture.runAsync(ffmpeg::destroyForcibly,
                CompletableFuture.delayedExecutor(properties.timeout().toMillis(), TimeUnit.MILLISECONDS));
        try {
            CompletableFuture<String> errors = CompletableFuture.supplyAsync(() -> errorsOf(ffmpeg), BESIDE);
            CompletableFuture<Void> feeding = CompletableFuture.runAsync(() -> feed(file, ffmpeg), BESIDE);
            LoudnessMeter meter = new LoudnessMeter();
            meter.read(ffmpeg.getInputStream());
            int exit = ffmpeg.waitFor();
            if (exit != 0) {
                throw new IOException("ffmpeg ended with " + exit + ": " + errors.join());
            }
            feeding.join();
            return meter;
        } catch (CompletionException e) {
            throw new IOException("the file broke off", e.getCause());
        } finally {
            limit.cancel(false);
            ffmpeg.destroyForcibly();
        }
    }

    /**
     * Copies the file into ffmpeg.
     *
     * @param file   the file, as it arrives
     * @param ffmpeg the program
     */
    private static void feed(InputStream file, Process ffmpeg) {
        try (OutputStream in = ffmpeg.getOutputStream()) {
            file.transferTo(in);
        } catch (IOException e) {
            // Half a file must not be taken for a whole one.
            ffmpeg.destroyForcibly();
            throw new CompletionException(e);
        }
    }

    /**
     * What ffmpeg says of its errors, read to the end so that it never waits for a reader.
     *
     * @param ffmpeg the program
     * @return the beginning of its error text
     */
    private static String errorsOf(Process ffmpeg) {
        try (InputStream errors = ffmpeg.getErrorStream()) {
            String text = new String(errors.readNBytes(ERROR_CHARS), StandardCharsets.UTF_8).strip();
            errors.transferTo(OutputStream.nullOutputStream());
            return text;
        } catch (IOException e) {
            return "";
        }
    }

    /**
     * Starts ffmpeg once, to see whether it is there.
     *
     * @return {@code true} when it answered
     */
    private boolean startsFfmpeg() {
        try {
            Process process = new ProcessBuilder(properties.ffmpeg(), "-version")
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return false;
            }
            return process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
