-- V1_24_0 — a station of a subject may point to some texts of a scholar's chapter (approved by the author on 2026-12-30): what a
-- geographer says of the mines or of the trade lies inside long parts. item_from, item_to: the first and the last of the texts, by
-- their places in the chapter (dua_item.position), or both null for the whole chapter. No row changes here; TopicImport writes them all.
ALTER TABLE topic_station_chapter
    ADD COLUMN item_from smallint,
    ADD COLUMN item_to   smallint,
    ADD CONSTRAINT ck_topic_station_chapter_items CHECK (num_nonnulls(item_from, item_to) IN (0, 2)
                                                         AND (item_from IS NULL OR (dua_chapter_id IS NOT NULL AND item_from > 0
                                                                                    AND item_to >= item_from)));
