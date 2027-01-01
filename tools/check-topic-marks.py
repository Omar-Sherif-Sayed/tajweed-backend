"""Finds the marks of sunnah.com that name another ayah than the one written beside them, in the chapters of the subjects.

A chapter's texts mark each ayah they quote by its number, and the number is sometimes that of a neighbour. The import shows the
ayah of the number, so a wrong one is written into "marks" of content/reviewed/topics.json. Run it after every new subject:

    python -X utf8 tools/check-topic-marks.py

Some ayahs begin with the same words («إن في خلق السموات والأرض» in 2:164 and 3:190), and a wrong mark between two such ayahs
is not seen by the comparison. "--twins" lists the marks whose words stand in another ayah too, to be read by eye in their hadith.

It only reads the database of the container tajweed-postgres, compares the written words with the marked ayah's letters, and
prints the marks with less than half of their words in it, with the ayahs nearby that hold them all. It ends with 1 when it
finds a mark that "marks" does not correct.
"""
import json
import pathlib
import re
import subprocess
import sys

LIST = pathlib.Path(__file__).parent.parent / "src/main/resources/content/reviewed/topics.json"
MARK = re.compile(r'\[quran sura="(\d+)" aya_start="(\d+)" aya_end="(\d+)"\]([^\[]{0,900})'
                  r'|quran\.com/(\d+)/(\d+)(?:-(\d+))?"?[^>]*>(.*?)</a>', re.S)
# read by eye: the mark is right, and the word beside it is al-Bukhari's explanation of a word of the ayah
RIGHT = {("bukhari/65/6.02", "6:65")}
AYAHS = "select json_agg(x) from (select surah_id s, number_in_surah n, text_uthmani t from ayah) x"
CHAPTERS = """select json_agg(x) from (select l.name || '/' || b.book_number || '/' || c.chapter_key k, concat_ws(' ',
    t.chapter_title, t.intro, (select string_agg(ht.body, ' ' order by h.position) from sunnah_hadith h join sunnah_hadith_text ht
    on ht.hadith_id = h.pk_id and ht.language = 'ar' where h.chapter_id = c.pk_id)) t from sunnah_chapter c
    join sunnah_book b on b.pk_id = c.book_id join sunnah_collection l on l.pk_id = b.collection_id
    left join sunnah_chapter_text t on t.chapter_id = c.pk_id and t.language = 'ar'
    where l.name || '/' || b.book_number || '/' || c.chapter_key in ('%s')) x"""


def query(sql):
    """Gives the rows of a query that returns one JSON value."""
    out = subprocess.run(["docker", "exec", "-i", "tajweed-postgres", "psql", "-U", "tajweed", "-d", "tajweed", "-At"],
                         input=sql, capture_output=True, encoding="utf-8", check=True).stdout
    return json.loads(out)


def letters(text):
    """Gives the words of a text by their letters, without marks and long vowels, as the two spellings differ in these."""
    text = re.sub(r"<[^>]*>", " ", text)
    text = re.sub("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640\u200e\u200f]", "", text).replace("ة", "ه")
    words = re.findall("[\u0621-\u064a\u0671]+", text)
    return [w for w in (re.sub("[اأإآءٱوىيئؤ]", "", w) for w in words) if w]


def twins(listed, ayahs, rows):
    """Prints the marks, not corrected yet, whose words stand one after the other in another ayah too."""
    joined, seen = {key: f" {' '.join(words)} " for key, words in ayahs.items()}, set()
    for row in rows:
        for m in MARK.finditer(row["t"]):
            surah, first, last, after = m.groups()[:4] if m[1] else m.groups()[4:]
            surah, first, last = int(surah), int(first), int(last or first)
            inside = re.match(r"([^{()}]{1,300})[)}]", after) or re.search(r"[{(](.*?)[)}]", after, re.S)
            words = letters(inside[1]) if inside else []
            mark = f"{surah}:{first}" + (f"-{last}" if last > first else "")
            if len(words) < 2 or (row["k"], mark) in seen or mark in listed["marks"].get(row["k"], {}):
                continue
            seen.add((row["k"], mark))
            others = [f"{s}:{n}" for (s, n), a in joined.items()
                      if f" {' '.join(words)} " in a and not (s == surah and first <= n <= last)]
            if others:
                print(row["k"], mark, "its words are also in", " ".join(others[:6]), "|", " ".join(inside[1].split()))


def main():
    """Compares every mark, prints those that differ and gives the exit code."""
    sys.stdout.reconfigure(encoding="utf-8")
    listed = json.loads(LIST.read_text(encoding="utf-8"))
    keys = {c for t in listed["topics"] for s in t["stations"] for c in s["chapters"] if c[0].islower()}
    ayahs = {(a["s"], a["n"]): letters(a["t"]) for a in query(AYAHS)}
    count, left = 0, 0
    rows = query(CHAPTERS % "','".join(sorted(keys)))
    if "--twins" in sys.argv[1:]:
        twins(listed, ayahs, rows)
        return 0
    for row in rows:
        for m in MARK.finditer(row["t"]):
            count += 1
            surah, first, last, after = m.groups()[:4] if m[1] else m.groups()[4:]
            surah, first, last = int(surah), int(first), int(last or first)
            inside = re.match(r"([^{()}]{1,300})[)}]", after) or re.search(r"[{(](.*?)[)}]", after, re.S)
            words = letters(inside[1] if inside else after[:80])
            held = {w for n in range(first, last + 1) for w in ayahs.get((surah, n), [])}
            if not words or sum(w in held for w in words) * 2 >= len(words):
                continue
            if (row["k"], f"{surah}:{first}") in RIGHT:
                continue
            mark = f"{surah}:{first}" + (f"-{last}" if last > first else "")
            known = listed["marks"].get(row["k"], {}).get(mark)
            near = [n for (s, n), a in ayahs.items() if s == surah and set(words) <= set(a)]
            left += known is None
            print(row["k"], mark, "corrected to " + known if known else f"NOT CORRECTED, its words are in {surah}:{near}",
                  " ".join((inside[1] if inside else after[:80]).split()))
    print(f"{count} marks in {len(keys)} chapters, {left} left to correct")
    return 1 if left else 0


if __name__ == "__main__":
    sys.exit(main())
