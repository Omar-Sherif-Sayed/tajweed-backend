package io.github.omarsherifsayed.tajweed.business.mosque.client;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * OpenStreetMap's Overpass API (its usage policy: an identifying User-Agent, at most 10,000 queries a day in sum —
 * wiki.openstreetmap.org/wiki/Overpass_API, read 2026-11-27).
 */
@HttpExchange(accept = "application/json")
public interface OverpassClient {

    /**
     * Runs a query.
     *
     * @param form the query as a form body: {@code data=<query>}, URL-encoded
     * @return the JSON answer, as text
     */
    @PostExchange(contentType = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    String interpret(@RequestBody String form);
}
