/**
 * What the migrations share: reading the content files with their checksums ({@link io.github.omarsherifsayed.tajweed.general.content.ContentFiles})
 * and the catalogue files of the repeatable migrations with their manifest ({@link db.migration.support.Catalogue}).
 * Only here — so that no migration depends on another, and an applied migration never changes because another one did
 * (the squash of 2026-12-01).
 */
package db.migration.support;
