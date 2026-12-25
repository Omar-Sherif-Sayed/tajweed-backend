package io.github.omarsherifsayed.tajweed.business.reciter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import io.github.omarsherifsayed.tajweed.business.reciter.client.SurahAudioReader;
import io.github.omarsherifsayed.tajweed.business.reciter.client.SurahLoudness;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Proves the seek bar's endpoint on a real PostgreSQL 18, with the reading of the file replaced (no network, no ffmpeg):
 * computing first, then ready and kept; what cannot be read is said to be unavailable; an old one is compared again.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SurahWaveformIntegrationTest {

    /** Reads the database directly. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Sends requests to the application without a server. */
    @Autowired
    private MockMvc mockMvc;

    /** Stands in for the network and ffmpeg. */
    @MockitoBean
    private SurahAudioReader reader;

    /** An mp3quran recitation of all the surahs. */
    private int mp3quran;

    /** ffmpeg is there. */
    @BeforeEach
    void prepare() {
        jdbcTemplate.update("delete from audio_waveform");
        mp3quran = jdbcTemplate.queryForObject("select min(pk_id) from recitation where provider = 'MP3QURAN' "
                + "and surah_count = 114", Integer.class);
        when(reader.isAvailable()).thenReturn(true);
    }

    @Test
    @DisplayName("202 first, then 200 with the values, kept in the table; an old row is compared again, not read again")
    void computesThenServes() throws Exception {
        when(reader.read(contains("/112.mp3"), eq(null), eq(null))).thenReturn(Optional.of(
                new SurahLoudness(1234L, "\"e\"", 250, (short) 100, new byte[] {0, (byte) 128, (byte) 255})));
        when(reader.read(contains("/112.mp3"), eq(1234L), eq("\"e\""))).thenReturn(Optional.empty());
        mockMvc.perform(get(path(mp3quran, 112)))
                .andExpect(status().isAccepted())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.status").value("COMPUTING"))
                .andExpect(jsonPath("$.data.peaks").doesNotExist());
        waitUntil("select count(*) from audio_waveform where recitation_id = " + mp3quran + " and surah_id = 112");
        mockMvc.perform(get(path(mp3quran, 112)))
                .andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG))
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.durationMs").value(250))
                .andExpect(jsonPath("$.data.stepMs").value(100))
                .andExpect(jsonPath("$.data.peaks").value("AID/"));

        jdbcTemplate.update("update audio_waveform set updated_at = now() - interval '31 days'");
        mockMvc.perform(get(path(mp3quran, 112))).andExpect(status().isOk());
        verify(reader, timeout(5_000)).read(any(), eq(1234L), eq("\"e\""));
        waitUntil("select count(*) from audio_waveform where updated_at > now() - interval '1 hour'");
        assertThat(jdbcTemplate.queryForObject("select count(*) from audio_waveform", Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("A file that fails is unavailable, not asked for again at once")
    void saysWhenItFailed() throws Exception {
        when(reader.read(contains("/113.mp3"), any(), any())).thenThrow(new IOException("cut"));
        mockMvc.perform(get(path(mp3quran, 113))).andExpect(status().isAccepted());
        Instant limit = Instant.now().plus(Duration.ofSeconds(10));
        while (mockMvc.perform(get(path(mp3quran, 113))).andReturn().getResponse().getStatus() != 200) {
            assertThat(Instant.now()).isBefore(limit);
            Thread.sleep(50);
        }
        mockMvc.perform(get(path(mp3quran, 113))).andExpect(jsonPath("$.data.status").value("UNAVAILABLE"));
        verify(reader).read(contains("/113.mp3"), any(), any());
    }

    @Test
    @DisplayName("EveryAyah has no surah file: unavailable; an unknown recitation 404; surah 115 400")
    void refusesTheRest() throws Exception {
        int everyAyah = jdbcTemplate.queryForObject("select min(pk_id) from recitation r where not exists (select 1 from "
                + "audio_source s where s.recitation_id = r.pk_id and s.kind = 'SURAH_FILE')", Integer.class);
        mockMvc.perform(get(path(everyAyah, 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("UNAVAILABLE"));
        mockMvc.perform(get(path(30_000, 1))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND_RECITATION"));
        mockMvc.perform(get(path(mp3quran, 115))).andExpect(status().isBadRequest());
    }

    /**
     * The endpoint's path.
     *
     * @param recitation the recitation
     * @param surah      the surah
     * @return the path
     */
    private static String path(int recitation, int surah) {
        return "/v1/recitations/" + recitation + "/surahs/" + surah + "/waveform";
    }

    /**
     * Waits until a count is one (at most ten seconds).
     *
     * @param sql the count
     * @throws InterruptedException if the test is stopped
     */
    private void waitUntil(String sql) throws InterruptedException {
        Instant limit = Instant.now().plus(Duration.ofSeconds(10));
        while (jdbcTemplate.queryForObject(sql, Integer.class) != 1) {
            assertThat(Instant.now()).as(sql).isBefore(limit);
            Thread.sleep(50);
        }
    }
}
