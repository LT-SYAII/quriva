#!/usr/bin/env python3
"""Refresh Quriva's catalog from Quranify's English reciter pages.

    python3 tools/scrape_quranify.py
    python3 tools/scrape_quranify.py /path/to/profiles/*.html

With arguments, pass the complete set of profile URLs or saved pages to include.
Only metadata and recording IDs are stored; portraits and MP3s stay on the CDN.
"""

import argparse
from html.parser import HTMLParser
import json
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from time import time_ns
from urllib.parse import urlsplit
from urllib.request import Request, urlopen


PROFILE_URL = re.compile(r"https://quranify\.pro/en/reciters/[a-z0-9-]+")
FEATURED = [
    "https://quranify.pro/en/reciters/abdullah-al-khalaf-sa",
    "https://quranify.pro/en/reciters/khalifa-al-taniji-ae",
    "https://quranify.pro/en/reciters/jaber-al-qaytan-kw",
]


class ProfilePage(HTMLParser):
    def __init__(self):
        super().__init__()
        self.canonical = ""
        self.in_script = False
        self.flight_chunks = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "link" and attrs.get("rel") == "canonical":
            self.canonical = attrs["href"]
        if tag == "script":
            self.in_script = True

    def handle_endtag(self, tag):
        if tag == "script":
            self.in_script = False

    def handle_data(self, data):
        if self.in_script:
            match = re.fullmatch(r"\s*self\.__next_f\.push\((.*)\);?\s*", data, re.S)
            if match:
                chunk = json.loads(match[1])
                if len(chunk) == 2 and chunk[0] == 1 and isinstance(chunk[1], str):
                    self.flight_chunks.append(chunk[1])

    def reciter(self):
        flight = "".join(self.flight_chunks)
        matches = list(re.finditer(r'"reciter"\s*:\s*(?=\{)', flight))
        if len(matches) != 1:
            raise ValueError(f"expected one reciter on the profile, found {len(matches)}")
        return json.JSONDecoder().raw_decode(flight, matches[0].end())[0]


def provider_id(value):
    if not re.fullmatch(r"[1-9][0-9]*", str(value)):
        raise ValueError(f"invalid provider ID: {value!r}")
    return str(value)


def media_url(url):
    parts = urlsplit(url)
    if parts.scheme != "https" or parts.netloc != "media.quranify.pro":
        raise ValueError(f"unexpected media URL: {url!r}")
    return url


def edition(moshaf):
    recordings = {}
    for row in moshaf["surah_list"]:
        number = int(row["surah_number"])
        if not 1 <= number <= 114 or number in recordings:
            raise ValueError(f"invalid or duplicate surah {number} in moshaf {moshaf['id']}")
        recordings[number] = provider_id(row["surah_id"])
    if not recordings or len(set(recordings.values())) != len(recordings):
        raise ValueError(f"missing or duplicate recording IDs in moshaf {moshaf['id']}")
    return {
        "id": provider_id(moshaf["id"]), "name": moshaf["name"],
        "server": media_url(moshaf["server"]), "recordings": dict(sorted(recordings.items())),
    }


def scrape(source):
    if PROFILE_URL.fullmatch(source):
        request = Request(source, headers={"User-Agent": "Quriva/2.8 (reciter catalog)", "Accept": "text/html"})
        with urlopen(request, timeout=30) as response:
            html = response.read().decode("utf-8")
        captured = time_ns()
    else:
        path = Path(source)
        html = path.read_text(encoding="utf-8")
        captured = path.stat().st_mtime_ns
    page = ProfilePage()
    page.feed(html)
    page.close()
    if not PROFILE_URL.fullmatch(page.canonical):
        raise ValueError(f"expected a Quranify English profile URL, got {page.canonical!r}")
    if PROFILE_URL.fullmatch(source) and page.canonical != source:
        raise ValueError(f"received a different profile: {page.canonical}")
    reciter = page.reciter()
    editions = [edition(moshaf) for moshaf in reciter["moshaf"]]
    if not editions or len({item['id'] for item in editions}) != len(editions):
        raise ValueError("missing or duplicate moshaf")
    return {
        "id": provider_id(reciter["id"]), "name": reciter["name"],
        "name_other_languages": reciter["name_other_languages"],
        "country_code": reciter["country_code"], "photo_url": media_url(reciter["photo_url"]),
        "profile": page.canonical, "retrievedAtMs": captured // 1_000_000,
        "moshaf": editions,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pages", nargs="*", default=FEATURED)
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[1]
                        / "app/src/main/assets/quranify_reciters.json")
    args = parser.parse_args()
    reciters = []
    for path in args.pages:
        try:
            reciters.append(scrape(path))
        except (KeyError, TypeError, ValueError, OSError) as error:
            parser.exit(1, f"{path}: {error}\n")
    if len({item['id'] for item in reciters}) != len(reciters):
        parser.exit(1, "duplicate reciter profiles\n")
    reciters.sort(key=lambda item: item['name'].casefold())
    payload = json.dumps({"reciters": reciters}, ensure_ascii=False, indent=2) + "\n"
    with TemporaryDirectory(dir=args.output.parent) as directory:
        snapshot = Path(directory) / "catalog.json"
        snapshot.write_text(payload, encoding="utf-8")
        snapshot.replace(args.output)


if __name__ == "__main__":
    main()
