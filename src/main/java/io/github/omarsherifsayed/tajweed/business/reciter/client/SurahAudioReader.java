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
import java.util.concurrent.atomic.AtomicLong;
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

    /** What is said of a file that stopped arriving. */
    private static final String STALLED = "the sound stopped arriving";

    /** How much of a file is passed to ffmpeg at a time. */
    private static final int BUFFER = 64 * 1024;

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
        // HTTP/1.1: a connection for each file, so that files read together do not wait for one another.
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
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
     * @throws IOException          if the file breaks off or stops arriving, ffmpeg fails, or the time limit passes
     * @throws InterruptedException if the application is stopping
     */
    private LoudnessMeter decode(InputStream file) throws IOException, InterruptedException {
        Process ffmpeg = new ProcessBuilder(List.of(properties.ffmpeg(), "-hide_banner", "-loglevel", "error",
                "-protocol_whitelist", "pipe", "-f", "mp3", "-i", "pipe:0", "-map", "0:a:0",
                "-ac", "1", "-ar", String.valueOf(LoudnessMeter.SAMPLE_RATE), "-f", "s16le", "pipe:1")).start();
        CompletableFuture<Void> limit = CompletableFuture.runAsync(ffmpeg::destroyForcibly,
                CompletableFuture.delayedExecutor(properties.timeout().toMillis(), TimeUnit.MILLISECONDS));
        AtomicLong arrived = new AtomicLong(System.nanoTime());
        BESIDE.execute(() -> watch(ffmpeg, arrived));
        try {
            CompletableFuture<String> errors = CompletableFuture.supplyAsync(() -> errorsOf(ffmpeg), BESIDE);
            CompletableFuture<Void> feeding = CompletableFuture.runAsync(() -> feed(file, ffmpeg, arrived), BESIDE);
            LoudnessMeter meter = new LoudnessMeter();
            try {
                meter.read(ffmpeg.getInputStream());
            } catch (IOException e) {
                // On Linux an ended program's output is closed under its reader; on Windows it only comes to its end.
                throw stalled(arrived) ? new IOException(STALLED, e) : e;
            }
            int exit = ffmpeg.waitFor();
            if (exit != 0) {
                throw new IOException(stalled(arrived) ? STALLED : "ffmpeg ended with " + exit + ": " + errors.join());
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
     * @param file    the file, as it arrives
     * @param ffmpeg  the program
     * @param arrived set to the time whenever a part arrives
     */
    private static void feed(InputStream file, Process ffmpeg, AtomicLong arrived) {
        try (OutputStream in = ffmpeg.getOutputStream()) {
            byte[] part = new byte[BUFFER];
            for (int n = file.read(part); n >= 0; n = file.read(part)) {
                arrived.set(System.nanoTime());
                in.write(part, 0, n);
            }
        } catch (IOException e) {
            // Half a file must not be taken for a whole one.
            ffmpeg.destroyForcibly();
            throw new CompletionException(e);
        }
    }

    /**
     * Whether nothing has arrived for longer than a file may stop.
     *
     * @param arrived when a part last arrived
     * @return {@code true} when the file has stopped arriving
     */
    private boolean stalled(AtomicLong arrived) {
        return System.nanoTime() - arrived.get() > properties.stall().toNanos();
    }

    /**
     * Ends ffmpeg when the file has stopped arriving: a connection that hangs would otherwise hold its place until the
     * whole time limit.
     *
     * @param ffmpeg  the program
     * @param arrived when a part last arrived
     */
    private void watch(Process ffmpeg, AtomicLong arrived) {
        long stall = properties.stall().toNanos();
        try {
            while (!ffmpeg.waitFor(Math.max(1, stall / 4), TimeUnit.NANOSECONDS)) {
                if (stalled(arrived)) {
                    ffmpeg.destroyForcibly();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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
