package io.github.omarsherifsayed.tajweed.business.reciter;

import static org.assertj.core.api.Assertions.assertThat;

import db.migration.R__01_Reciters;
import db.migration.R__02_Radios;
import io.github.omarsherifsayed.tajweed.TestcontainersConfiguration;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.api.migration.Context;
import org.flywaydb.core.api.migration.JavaMigration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Proves that the repeatable catalogue migrations write the <b>difference</b> with the database (the author's decision
 * of 2026-12-01): run again on a catalogue that was changed by hand, they put back what differs from the reviewed files,
 * remove what the files do not hold, and leave the rest — the same rows, the same ids — untouched.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class CatalogueSyncIntegrationTest {

    /** Reads and changes the database directly. */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** The application's database, for the migrations' own connection. */
    @Autowired
    private DataSource dataSource;

    @Test
    @DisplayName("Run again, the catalogues restore every changed row, remove a stray one and keep the others' ids")
    void restoresTheReviewedCatalogue() throws Exception {
        List<Map<String, Object>> recitations = snapshot("select * from recitation order by pk_id");
        List<Map<String, Object>> sources = snapshot("select pk_id, recitation_id, priority, url_template "
                + "from audio_source order by pk_id");
        List<Map<String, Object>> stations = snapshot("select pk_id, provider_key, reciter_id, name_ar "
                + "from radio_station order by pk_id");
        Integer timings = jdbcTemplate.queryForObject("select count(*) from ayah_timing", Integer.class);
        Integer surahs = jdbcTemplate.queryForObject("select count(*) from recitation_surah", Integer.class);
        String reciterName = jdbcTemplate.queryForObject("select name_en from reciter where pk_id = 1", String.class);

        // given: the catalogue changed by hand — a name, a source, a station, timings and surahs lost, a stray row
        jdbcTemplate.update("update reciter set name_en = 'changed' where pk_id = 1");
        jdbcTemplate.update("update recitation set name_ar = 'changed' where pk_id = 5");
        jdbcTemplate.update("update audio_source set url_template = 'https://example.org/{surah}' "
                + "where recitation_id = 5 and priority = 2");
        jdbcTemplate.update("update radio_station set name_ar = 'changed' where pk_id = 1");
        jdbcTemplate.update("delete from ayah_timing where recitation_id = 1 and surah_id = 2");
        jdbcTemplate.update("delete from recitation_surah where recitation_id = 3 and surah_id = 1");
        jdbcTemplate.update("insert into recitation (pk_id, reciter_id, riwayah_id, name_ar, name_en, provider, "
                + "surah_count, has_timings) values (999, 1, 1, 'stray', 'stray', 'EVERYAYAH', 1, false)");
        jdbcTemplate.update("insert into recitation_surah (recitation_id, surah_id) values (999, 1)");

        // when
        run(new R__01_Reciters());
        run(new R__02_Radios());

        // then
        assertThat(jdbcTemplate.queryForObject("select name_en from reciter where pk_id = 1", String.class))
                .isEqualTo(reciterName);
        assertThat(snapshot("select * from recitation order by pk_id")).usingRecursiveComparison()
                .ignoringFields("updated_at").isEqualTo(recitations);
        assertThat(snapshot("select pk_id, recitation_id, priority, url_template from audio_source order by pk_id"))
                .isEqualTo(sources);
        assertThat(snapshot("select pk_id, provider_key, reciter_id, name_ar from radio_station order by pk_id"))
                .isEqualTo(stations);
        assertThat(jdbcTemplate.queryForObject("select count(*) from ayah_timing", Integer.class)).isEqualTo(timings);
        assertThat(jdbcTemplate.queryForObject("select count(*) from recitation_surah", Integer.class)).isEqualTo(surahs);
    }

    /**
     * The rows of a query, to compare before and after.
     *
     * @param sql the query
     * @return its rows
     */
    private List<Map<String, Object>> snapshot(String sql) {
        return jdbcTemplate.queryForList(sql);
    }

    /**
     * Runs a migration in its own transaction, as Flyway does.
     *
     * @param migration the migration
     * @throws Exception if it fails
     */
    private void run(JavaMigration migration) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            migration.migrate(new Context() {
                @Override
                public Configuration getConfiguration() {
                    return null;
                }

                @Override
                public Connection getConnection() {
                    return connection;
                }
            });
            connection.commit();
        }
    }
}
