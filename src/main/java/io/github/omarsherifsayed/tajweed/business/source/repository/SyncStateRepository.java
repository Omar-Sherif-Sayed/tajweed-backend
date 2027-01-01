package io.github.omarsherifsayed.tajweed.business.source.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Says whether what an import or a sync brings is there.
 */
@Repository
@RequiredArgsConstructor
public class SyncStateRepository {

    /** The database. */
    private final JdbcTemplate jdbc;

    /**
     * Whether all of some imports ended well the last time.
     *
     * @param codes their codes in {@code content_sync}
     * @return {@code true} when every one did
     */
    public boolean endedWell(String... codes) {
        Integer well = jdbc.queryForObject("select count(*) from content_sync where code = any (?) and status = 'OK'", Integer.class,
                (Object) codes);
        return well != null && well == codes.length;
    }
}
