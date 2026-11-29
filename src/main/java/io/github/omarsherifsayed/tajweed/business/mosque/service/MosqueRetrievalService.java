package io.github.omarsherifsayed.tajweed.business.mosque.service;

import io.github.omarsherifsayed.tajweed.business.mosque.schema.response.DtoMosqueCell;

/** Serves the mosques of a square (F46). */
public interface MosqueRetrievalService {

    /**
     * The mosques of a square: the kept answer when it is fresh, otherwise OpenStreetMap is asked once and the answer
     * kept. When OpenStreetMap cannot be asked, an old answer is served; with none, the request fails.
     *
     * @param cell the square, {@code latIndex:lonIndex}
     * @return the square and its mosques
     */
    DtoMosqueCell getCell(String cell);
}
