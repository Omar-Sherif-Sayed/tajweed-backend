-- V1_5_0 — nearby mosques — filled at run time from OpenStreetMap, never by a migration.
-- Squashed on 2026-12-01 before the first deployment (the author's decision: tajweed-docs/docs/plan/review-2026-12-01.md
-- §3): the statements below are those of the earlier migrations named in each part, unchanged.

-- ---- formerly V1_9_0 — nearby mosques, F46 (the author, 2026-11-29: «أعمل الجدولين الخاصين بالمساجد القريبة»; the columns as proposed in
-- tajweed-docs/docs/data-sources/candidates-2026-11-27.md §3.1). The world is cut into half-degree squares (≈ 55 km);
-- the first time a client asks for a square, the backend asks OpenStreetMap's Overpass API once for the mosques in it
-- (amenity=place_of_worship + religion=muslim) and keeps the answer, refreshed after 30 days. A square with no mosque is
-- kept too, so it is not asked again. No migration writes these rows. The data is OpenStreetMap's, © OpenStreetMap
-- contributors, under the ODbL — this table is a derived database, offered under the same licence through the API.
-- Not kept: the editors' user names and ids. Every column: docs/database/README.md.

CREATE TABLE osm_mosque_cell (
    pk_id        serial      CONSTRAINT pk_osm_mosque_cell PRIMARY KEY,
    cell         varchar(16) NOT NULL,
    mosque_count integer     NOT NULL CONSTRAINT ck_osm_mosque_cell_count CHECK (mosque_count >= 0),
    fetched_at   timestamptz NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uk_osm_mosque_cell_cell UNIQUE (cell)
);

CREATE TABLE osm_mosque (
    pk_id         serial       CONSTRAINT pk_osm_mosque PRIMARY KEY,
    cell_id       integer      NOT NULL CONSTRAINT fk_osm_mosque_cell REFERENCES osm_mosque_cell (pk_id) ON DELETE CASCADE,
    osm_type      varchar(8)   NOT NULL CONSTRAINT ck_osm_mosque_osm_type CHECK (osm_type IN ('node', 'way', 'relation')),
    osm_id        bigint       NOT NULL,
    name          varchar(300),
    name_ar       varchar(300),
    latitude      numeric(9,6) NOT NULL CONSTRAINT ck_osm_mosque_latitude CHECK (latitude BETWEEN -90 AND 90),
    longitude     numeric(9,6) NOT NULL CONSTRAINT ck_osm_mosque_longitude CHECK (longitude BETWEEN -180 AND 180),
    osm_timestamp timestamptz,
    imported_at   timestamptz  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uk_osm_mosque UNIQUE (osm_type, osm_id)
);
CREATE INDEX ix_osm_mosque_cell ON osm_mosque (cell_id);
