package io.github.omarsherifsayed.tajweed.business.topic.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.tafsir.mapper.TafsirMapper;
import io.github.omarsherifsayed.tajweed.business.topic.repository.TopicRepository;
import io.github.omarsherifsayed.tajweed.business.topic.repository.TopicRepository.InBook;
import io.github.omarsherifsayed.tajweed.business.topic.repository.TopicRepository.Place;
import io.github.omarsherifsayed.tajweed.business.topic.repository.TopicRepository.Station;
import io.github.omarsherifsayed.tajweed.business.topic.repository.TopicRepository.Topic;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopic;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicBook;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicGroup;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicName;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassagePage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarPlace;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStation;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicStationSummary;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSummary;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopics;
import io.github.omarsherifsayed.tajweed.business.topic.service.PassageRetrievalService;
import io.github.omarsherifsayed.tajweed.business.topic.service.TopicRetrievalService;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the topics, and the texts they point to from the tables they are kept in: the ayahs from the Tanzil text, the
 * explanations from the tafsir, the chapters through the hadith module.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TopicRetrievalServiceImpl implements TopicRetrievalService {

    /** Reads the subjects. */
    private final TopicRepository repository;

    /** Reads the chapters. */
    private final HadithCollectionRetrievalService hadiths;

    /** Reads the passages of the Quran. */
    private final PassageRetrievalService passages;

    /**
     * {@inheritDoc}
     *
     * @return the groups
     */
    @Override
    public DtoTopics getTopics() {
        Map<String, DtoTopicGroup> groups = new LinkedHashMap<>();
        List<Topic> shown = repository.shown();
        List<DtoTopicSummary> summaries = summaries(shown);
        for (int i = 0; i < shown.size(); i++) {
            Topic t = shown.get(i);
            groups.computeIfAbsent(t.group(), k -> new DtoTopicGroup(t.group(), t.groupName(), new ArrayList<>()))
                    .topics().add(summaries.get(i));
        }
        return new DtoTopics(List.copyOf(groups.values()));
    }

    /**
     * {@inheritDoc}
     *
     * @return the names, in the order of the groups
     */
    @Override
    public List<DtoTopicName> getNames() {
        return repository.shown().stream().map(t -> new DtoTopicName(t.code(), t.name())).toList();
    }

    /**
     * {@inheritDoc}
     *
     * @param code its code
     * @return the subject
     */
    @Override
    public DtoTopic getTopic(String code) {
        Topic t = find(code);
        List<InBook> books = repository.books(t.id());
        Map<Integer, Integer> quoted = repository.quotedByStation(t.id());
        List<DtoTopicStationSummary> stations = repository.stations(t.id()).stream().map(s -> {
            List<InBook> own = books.stream().filter(b -> b.station() == s.position()).toList();
            return new DtoTopicStationSummary(s.position(), s.title(), sum(own), quoted.getOrDefault(s.position(), 0), together(own));
        }).toList();
        return new DtoTopic(summary(t), t.groupName(), stations, together(books), tafsirName(t), repository.surahs(t.id()), links(t, 0));
    }

    /**
     * {@inheritDoc}
     *
     * @param code     the subject's code
     * @param position the station's place, from 1
     * @return the station
     */
    @Override
    public DtoTopicStation getStation(String code, int position) {
        Topic t = find(code);
        List<Station> stations = repository.stations(t.id());
        if (position < 1 || position > stations.size()) {
            throw new BaseException(ErrorCode.NOT_FOUND_TOPIC);
        }
        List<String> path = stations.stream().map(Station::title).toList();
        int station = stations.get(position - 1).id();
        List<DtoTopicPassage> quoted = passages(repository.quoted(t.id(), station));
        List<DtoTopicPassage> explained = passages(repository.explained(t.id(), station));
        List<DtoHadithChapter> chapters = repository.hadithChapters(station).stream()
                .map(c -> hadiths.getChapter(c.id(), c.own())).flatMap(Optional::stream).toList();
        List<DtoTopicScholarPlace> scholars = repository.scholarChapters(station);
        List<DtoCredit> credits = Stream.of(
                Optional.of(TafsirMapper.QURAN_FOUNDATION).filter(c -> !quoted.isEmpty() || !explained.isEmpty()),
                Optional.of(HadithMapper.SUNNAH_COM).filter(c -> !chapters.isEmpty())).flatMap(Optional::stream).toList();
        return new DtoTopicStation(summary(t), position, path.get(position - 1), path, quoted, tafsirName(t), explained, chapters, scholars,
                links(t, station), credits);
    }

    /**
     * {@inheritDoc}
     *
     * @param code  the subject's code
     * @param surah one surah, or {@code null} for all
     * @param page  the page, from 0
     * @param size  the page's size
     * @return the page
     */
    @Override
    public DtoTopicPassagePage getAyahs(String code, Integer surah, int page, int size) {
        Topic t = find(code);
        return new DtoTopicPassagePage(tafsirName(t), passages(repository.explained(t.id(), surah, page, size)), page, size,
                repository.countExplained(t.id(), surah), TafsirMapper.QURAN_FOUNDATION);
    }

    /**
     * A subject shown, or {@code NOT_FOUND_TOPIC}.
     *
     * @param code its code
     * @return the subject
     */
    private Topic find(String code) {
        return repository.shown(code).orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_TOPIC));
    }

    /**
     * A subject, counted.
     *
     * @param t the subject
     * @return the response object
     */
    private DtoTopicSummary summary(Topic t) {
        return summaries(List.of(t)).getFirst();
    }

    /**
     * Some subjects, counted: each thing is counted once for all of them.
     *
     * @param topics the subjects
     * @return their response objects, in the same order
     */
    private List<DtoTopicSummary> summaries(List<Topic> topics) {
        if (topics.isEmpty()) {
            return List.of();
        }
        List<Integer> ids = topics.stream().map(Topic::id).toList();
        Map<Integer, Integer> stations = repository.countStations(ids);
        Map<Integer, Integer> hadiths = repository.countHadiths(ids);
        Map<Integer, Integer> quoted = repository.countQuoted(ids);
        Map<Integer, Place> openings = repository.openings(ids);
        return topics.stream().map(t -> {
            Place o = openings.get(t.id());
            return new DtoTopicSummary(t.code(), t.name(), stations.getOrDefault(t.id(), 0), hadiths.getOrDefault(t.id(), 0),
                    quoted.getOrDefault(t.id(), 0), o == null ? null : passages.getPassage(o.surah(), o.from(), o.to(), false));
        }).toList();
    }

    /**
     * The hadiths of some chapters.
     *
     * @param chapters the chapters
     * @return their number
     */
    private static int sum(List<InBook> chapters) {
        return chapters.stream().mapToInt(c -> c.book().hadiths()).sum();
    }

    /**
     * The books of some chapters, each once with its hadiths together.
     *
     * @param chapters the chapters
     * @return the books, in their order
     */
    private static List<DtoTopicBook> together(List<InBook> chapters) {
        Map<String, DtoTopicBook> books = new LinkedHashMap<>();
        chapters.stream().sorted((a, b) -> Integer.compare(a.order(), b.order())).map(InBook::book).forEach(b ->
                books.merge(b.name(), b, (x, y) -> new DtoTopicBook(x.name(), x.titleAr(), x.titleEn(), x.hadiths() + y.hadiths())));
        return List.copyOf(books.values());
    }

    /**
     * The subjects linked to a subject or to one of its stations.
     *
     * @param t       the subject
     * @param station the station's key, or 0 for the whole subject
     * @return those shown, in their order
     */
    private List<DtoTopicSummary> links(Topic t, int station) {
        return summaries(repository.linked(t.id(), station).stream().map(repository::shown).flatMap(Optional::stream).toList());
    }

    /**
     * The name of the book whose explanations name a subject.
     *
     * @param t the subject
     * @return its Arabic name, or {@code null} when it was not fetched yet
     */
    private String tafsirName(Topic t) {
        return repository.tafsirName(t.id()).orElse(null);
    }

    /**
     * Passages with their ayahs and their explanations.
     *
     * @param places where they stand
     * @return the passages
     */
    private List<DtoTopicPassage> passages(List<Place> places) {
        return places.stream().map(p -> passages.getPassage(p.surah(), p.from(), p.to(), true)).toList();
    }
}
