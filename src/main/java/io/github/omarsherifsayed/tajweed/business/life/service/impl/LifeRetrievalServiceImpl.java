package io.github.omarsherifsayed.tajweed.business.life.service.impl;

import io.github.omarsherifsayed.tajweed.business.hadith.mapper.HadithMapper;
import io.github.omarsherifsayed.tajweed.business.hadith.schema.response.DtoHadithChapter;
import io.github.omarsherifsayed.tajweed.business.hadith.service.HadithCollectionRetrievalService;
import io.github.omarsherifsayed.tajweed.business.life.repository.LifeRepository;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLife;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeBook;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeChapter;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeDate;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeGroup;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeGroupHadith;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeLink;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeName;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePart;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartNames;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePartPage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePassage;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePlace;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeSummary;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifePerson;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeTeacher;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLifeTeachers;
import io.github.omarsherifsayed.tajweed.business.life.schema.response.DtoLives;
import io.github.omarsherifsayed.tajweed.business.life.service.LifePart;
import io.github.omarsherifsayed.tajweed.business.life.service.LifeRetrievalService;
import io.github.omarsherifsayed.tajweed.business.source.schema.response.DtoCredit;
import io.github.omarsherifsayed.tajweed.business.tafsir.mapper.TafsirMapper;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicPassage;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicScholarChapter;
import io.github.omarsherifsayed.tajweed.business.topic.schema.response.DtoTopicSurah;
import io.github.omarsherifsayed.tajweed.business.topic.service.PassageRetrievalService;
import io.github.omarsherifsayed.tajweed.business.topic.text.OpeningWords;
import io.github.omarsherifsayed.tajweed.general.exception.BaseException;
import io.github.omarsherifsayed.tajweed.general.exception.ErrorCode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the Lives, and the texts they point to from the tables they are kept in: the ayahs from the Tanzil text, the chapters of hadith
 * through the hadith module, the scholars' chapters by their titles and their opening words.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LifeRetrievalServiceImpl implements LifeRetrievalService {

    /** The book whose chapters the prophets' stories are. */
    private static final String STORIES = "QISAS_ANBIYA";

    /** The book the Seerah follows. */
    private static final String SEERAH = "SIRA_IBN_HISHAM";

    /** Its chapters that list Companions by name: those of al-Aqabah, of Badr, the martyrs of Uhud, and the Mothers of the Believers. */
    private static final List<Integer> LISTS = List.of(109, 147, 148, 163, 260);

    /** Reads the Lives. */
    private final LifeRepository repository;

    /** Reads the hadiths. */
    private final HadithCollectionRetrievalService hadiths;

    /** Reads the passages of the Quran. */
    private final PassageRetrievalService passages;

    /**
     * {@inheritDoc}
     *
     * @return the parts
     */
    @Override
    public DtoLives getLives() {
        return new DtoLives(Arrays.stream(LifePart.values()).map(this::part).toList());
    }

    /**
     * {@inheritDoc}
     *
     * @return the parts, with the names of their lives
     */
    @Override
    public List<DtoLifePartNames> getNames() {
        return Arrays.stream(LifePart.values())
                .map(part -> new DtoLifePartNames(part.getPath(), repository.lives(part).stream().map(l -> new DtoLifeName(l.code(), l.nameAr())).toList()))
                .toList();
    }

    /**
     * {@inheritDoc}
     *
     * @param path its name in the address
     * @return the part
     */
    @Override
    public DtoLifePartPage getPart(String path) {
        LifePart part = find(path);
        List<DtoLifeGroupHadith> opening = repository.groupHadiths(part).stream()
                .flatMap(g -> hadiths.getHadith(g.hadith()).map(h -> new DtoLifeGroupHadith(g.group(), h)).stream()).toList();
        List<DtoTopicScholarChapter> chapters = switch (part) {
            case PROPHET -> repository.titlesInNoProphet(STORIES);
            case SEERAH -> repository.titles(SEERAH);
            case COMPANION -> repository.titles(SEERAH).stream().filter(c -> LISTS.contains(c.number())).toList();
            case SCHOLAR -> List.of();
        };
        return new DtoLifePartPage(part(part), opening, links(part, null), chapters);
    }

    /**
     * {@inheritDoc}
     *
     * @param path its part's name in the address
     * @param code its code
     * @return the life
     */
    @Override
    public DtoLife getLife(String path, String code) {
        LifePart part = find(path);
        DtoLifePart whole = part(part);
        List<DtoLifeSummary> lives = whole.lives();
        int at = lives.stream().map(DtoLifeSummary::code).toList().indexOf(code);
        if (at < 0) {
            throw new BaseException(ErrorCode.NOT_FOUND_LIFE);
        }
        DtoLifeSummary life = lives.get(at);
        int id = repository.lives(part).get(at).id();
        List<DtoLifeName> stage = part == LifePart.SEERAH
                ? lives.stream().filter(l -> l.groups().getFirst().equals(life.groups().getFirst())).map(LifeRetrievalServiceImpl::name).toList() : List.of();
        List<DtoTopicPassage> named = repository.ayahs(id).stream().map(a -> passages.getPassage(a.surah(), a.ayah(), a.ayah(), true)).toList();
        List<DtoHadithChapter> hadithChapters = repository.hadithChapters(id).stream()
                .flatMap(c -> hadiths.getChapter(c.id(), c.own()).stream()).toList();
        List<DtoCredit> credits = Stream.of(
                Optional.of(TafsirMapper.QURAN_FOUNDATION).filter(c -> !named.isEmpty()),
                Optional.of(HadithMapper.SUNNAH_COM).filter(c -> !hadithChapters.isEmpty())).flatMap(Optional::stream).toList();
        return new DtoLife(part.getPath(), life, whole.groups().stream().filter(g -> life.groups().contains(g.code())).toList(), at + 1,
                lives.size(), stage, at == 0 ? null : name(lives.get(at - 1)), at + 1 == lives.size() ? null : name(lives.get(at + 1)),
                named, quoted(id), hadithChapters, chapters(id), links(part, code), passages.getTafsirName(), credits);
    }

    /**
     * {@inheritDoc}
     *
     * @param path its part's name in the address
     * @param code its code
     * @return the men and the links
     */
    @Override
    public DtoLifeTeachers getTeachers(String path, String code) {
        Integer life = path == null ? null : repository.lives(find(path)).stream().filter(l -> l.code().equals(code)).findFirst()
                .orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_LIFE)).id();
        List<DtoLifeTeacher> links = repository.teachers(life);
        Set<String> in = links.stream().flatMap(l -> Stream.of(l.student(), l.teacher())).collect(Collectors.toSet());
        List<DtoLifePerson> people = repository.people().stream().filter(p -> in.contains(p.key())).toList();
        return new DtoLifeTeachers(people, links);
    }

    /**
     * {@inheritDoc}
     *
     * @param surah the surah
     * @param from  the first ayah
     * @param to    the last ayah
     * @return the passage
     */
    @Override
    public DtoLifePassage getPassage(int surah, int from, int to) {
        return new DtoLifePassage(passages.getTafsirName(), passages.getPassage(surah, from, to, true), TafsirMapper.QURAN_FOUNDATION);
    }

    /**
     * The part an address asks for, or {@code NOT_FOUND_LIFE}.
     *
     * @param path its name there
     * @return the part
     */
    private static LifePart find(String path) {
        return LifePart.of(path).orElseThrow(() -> new BaseException(ErrorCode.NOT_FOUND_LIFE));
    }

    /**
     * A life by its name.
     *
     * @param life the life
     * @return the name with its code
     */
    private static DtoLifeName name(DtoLifeSummary life) {
        return new DtoLifeName(life.code(), life.nameAr());
    }

    /**
     * A part with its groups and its lives, counted.
     *
     * @param part the part
     * @return the response object
     */
    private DtoLifePart part(LifePart part) {
        List<DtoLifeGroup> groups = repository.groups(part);
        Map<Integer, List<String>> in = repository.groupsOfLives(part);
        Map<Integer, List<LifeRepository.Count>> counts = repository.counts(part);
        Map<Integer, List<DtoTopicSurah>> surahs = repository.surahs(part);
        Map<Integer, List<DtoLifeDate>> dates = repository.dates(part);
        Map<Integer, List<DtoLifeBook>> books = repository.books(part);
        List<DtoLifeSummary> lives = repository.lives(part).stream().map(l -> {
            LifeRepository.Count count = counts.getOrDefault(l.id(), List.of(new LifeRepository.Count(0, 0))).getFirst();
            return new DtoLifeSummary(l.code(), l.nameAr(), l.diedAh(), in.getOrDefault(l.id(), List.of()), count.hadiths(), count.chapters(),
                    surahs.getOrDefault(l.id(), List.of()), dates.getOrDefault(l.id(), List.of()), books.getOrDefault(l.id(), List.of()));
        }).toList();
        return new DtoLifePart(part.getPath(), groups, lives);
    }

    /**
     * The kinships the Quran states.
     *
     * @param part the part
     * @param code one life, on either side, or {@code null} for all
     * @return the kinships, in the order of the list
     */
    private List<DtoLifeLink> links(LifePart part, String code) {
        return repository.kinships(part, code).stream().map(k -> new DtoLifeLink(k.code(), k.name(), k.linkedCode(), k.linkedName(), k.kind(),
                passages.getPassage(k.ayah().surah(), k.ayah().ayah(), k.ayah().ayah(), false))).toList();
    }

    /**
     * The scholars' chapters of a life, each with its first words and its length.
     *
     * @param life its row
     * @return the chapters, in their order
     */
    private List<DtoLifeChapter> chapters(int life) {
        return repository.scholarChapters(life).stream().map(c -> {
            String text = c.text().strip();
            return new DtoLifeChapter(c.book(), c.title(), c.author(), c.number(), c.name(), OpeningWords.of(text),
                    text.isEmpty() ? 0 : text.split("\\s+").length);
        }).toList();
    }

    /**
     * The places of the Quran the first scholar's book quotes in a life's chapters: joined where they touch, in the order of the mushaf.
     *
     * @param life its row
     * @return the places
     */
    private List<DtoLifePlace> quoted(int life) {
        List<DtoLifePlace> places = new ArrayList<>();
        for (DtoLifePlace next : repository.quoted(life)) {
            DtoLifePlace last = places.isEmpty() ? null : places.getLast();
            if (last != null && last.surah() == next.surah() && next.ayahFrom() <= last.ayahTo() + 1) {
                places.set(places.size() - 1, new DtoLifePlace(last.surah(), last.surahName(), last.ayahFrom(),
                        Math.max(last.ayahTo(), next.ayahTo())));
            } else {
                places.add(next);
            }
        }
        return places;
    }
}
