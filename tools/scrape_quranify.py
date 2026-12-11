#!/usr/bin/env python3
"""Refresh Quriva's catalog from Quranify's public reciter pages.

    python3 tools/scrape_quranify.py
    python3 tools/scrape_quranify.py /path/to/profiles/*.html

By default, discover profiles and their translations in the reciter sitemap
and check the IDs against the public directory. With arguments, pass the
English profile URLs or saved pages to include and any localized versions.
Only fields that differ from English are stored per locale. Media stays on the CDN.
"""

import argparse
from concurrent.futures import ThreadPoolExecutor
import gzip
from html.parser import HTMLParser
import json
from pathlib import Path
import re
from tempfile import TemporaryDirectory
from time import time_ns
from urllib.parse import urlsplit
from urllib.request import Request, urlopen
from xml.etree import ElementTree


PROFILE_URL = re.compile(r"https://quranify\.pro/(?P<locale>[a-z]{2}(?:-[a-zA-Z0-9]+)*)/reciters/[a-z0-9-]+")
DIRECTORY = "https://quranify.pro/en/reciters"
RECITER_SITEMAP = "https://quranify.pro/sitemaps/sitemap/reciters.xml"


class ProfilePage(HTMLParser):
    def __init__(self):
        super().__init__()
        self.canonical = ""
        self.in_script = False
        self.in_json_ld = False
        self.profile_bio = None
        self.flight_chunks = []

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if tag == "link" and attrs.get("rel") == "canonical":
            self.canonical = attrs["href"]
        if tag == "script":
            self.in_script = True
            self.in_json_ld = attrs.get("type") == "application/ld+json"

    def handle_endtag(self, tag):
        if tag == "script":
            self.in_script = False
            self.in_json_ld = False

    def handle_data(self, data):
        if self.in_json_ld:
            for node in json.loads(data).get("@graph", []):
                if node.get("@type") == "ProfilePage":
                    self.profile_bio = node["mainEntity"].get("description")
        elif self.in_script:
            match = re.fullmatch(r"\s*self\.__next_f\.push\((.*)\);?\s*", data, re.S)
            if match:
                chunk = json.loads(match[1])
                if len(chunk) == 2 and chunk[0] == 1 and isinstance(chunk[1], str):
                    self.flight_chunks.append(chunk[1])

    def field(self, key, opening):
        flight = "".join(self.flight_chunks)
        matches = list(re.finditer(rf'"{key}"\s*:\s*(?={re.escape(opening)})', flight))
        if len(matches) != 1:
            raise ValueError(f"expected one {key} field, found {len(matches)}")
        return json.JSONDecoder().raw_decode(flight, matches[0].end())[0]

    def reciter(self):
        reciter = self.field("reciter", "{")
        # Long biographies can be indirect Flight strings. The same profile
        # publishes the full text in its structured Person description.
        if re.fullmatch(r"\$[0-9a-f]+", reciter.get("bio") or ""):
            if not self.profile_bio:
                raise ValueError("profile biography reference has no published description")
            reciter["bio"] = self.profile_bio
        return reciter


def fetch(url, accept):
    request = Request(url, headers={
        "User-Agent": "Quriva/2.8 (reciter catalog)", "Accept": accept, "Accept-Encoding": "gzip",
    })
    with urlopen(request, timeout=30) as response:
        body = response.read()
        if response.headers.get("Content-Encoding") == "gzip":
            body = gzip.decompress(body)
        return body.decode("utf-8")


def discover_profiles():
    sitemap = ElementTree.fromstring(fetch(RECITER_SITEMAP, "application/xml"))
    urls = [loc.text or "" for loc in sitemap.findall("{*}url/{*}loc")]
    if not urls or len(urls) != len(set(urls)) or not all(PROFILE_URL.fullmatch(url) for url in urls):
        raise ValueError(f"{RECITER_SITEMAP}: missing, duplicate, or invalid profile URLs")
    page = ProfilePage()
    page.feed(fetch(DIRECTORY, "text/html"))
    page.close()
    directory = page.field("initialReciters", "[")
    ids = {provider_id(row["id"]) for row in directory}
    if len(ids) != len(directory):
        raise ValueError(f"{DIRECTORY}: duplicate reciter IDs")
    english_count = sum(url.startswith(DIRECTORY + "/") for url in urls)
    if len(ids) != english_count:
        raise ValueError(f"{DIRECTORY}: {len(ids)} directory IDs but {english_count} English sitemap profiles")
    return urls, ids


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
    hls_ready = []
    for row in moshaf["surah_list"]:
        number = int(row["surah_number"])
        if not 1 <= number <= 114 or number in recordings:
            raise ValueError(f"invalid or duplicate surah {number} in moshaf {moshaf['id']}")
        recordings[number] = provider_id(row["surah_id"])
        if row["hls_ready"]:
            hls_ready.append(number)
    if not recordings or len(set(recordings.values())) != len(recordings):
        raise ValueError(f"missing or duplicate recording IDs in moshaf {moshaf['id']}")
    return {
        "id": provider_id(moshaf["id"]), "name": moshaf["name"],
        "server": media_url(moshaf["server"]), "moshaf_type": moshaf["moshaf_type"],
        "recordings": dict(sorted(recordings.items())), "hls_ready_surahs": sorted(hls_ready),
    }


def scrape(source):
    if PROFILE_URL.fullmatch(source):
        html = fetch(source, "text/html")
        captured = time_ns()
    else:
        path = Path(source)
        html = path.read_text(encoding="utf-8")
        captured = path.stat().st_mtime_ns
    page = ProfilePage()
    page.feed(html)
    page.close()
    if not PROFILE_URL.fullmatch(page.canonical):
        raise ValueError(f"expected a Quranify reciter profile URL, got {page.canonical!r}")
    if PROFILE_URL.fullmatch(source) and page.canonical != source:
        raise ValueError(f"received a different profile: {page.canonical}")
    reciter = page.reciter()
    if reciter.get("photo_url"):
        media_url(reciter["photo_url"])
    editions = [edition(moshaf) for moshaf in reciter["moshaf"]]
    if not editions or len({item['id'] for item in editions}) != len(editions):
        raise ValueError("missing or duplicate moshaf")
    for link in reciter["social_links"]:
        url = urlsplit(link["url"])
        if url.scheme not in ("http", "https") or not url.hostname:
            raise ValueError(f"invalid social link: {link['url']}")
    return {
        **reciter, "id": provider_id(reciter["id"]),
        "profile": page.canonical, "retrievedAtMs": captured // 1_000_000,
        "moshaf": editions,
    }


def scrape_source(source):
    try:
        return scrape(source)
    except (KeyError, TypeError, ValueError, OSError) as error:
        raise ValueError(f"{source}: {error}") from error


def collect_profiles(sources):
    by_id = {}
    with ThreadPoolExecutor(max_workers=4) as pool:
        for row in pool.map(scrape_source, sources):
            locale = PROFILE_URL.fullmatch(row["profile"])["locale"]
            variants = by_id.setdefault(row["id"], {})
            if locale in variants:
                raise ValueError(f"duplicate {locale} profile for reciter {row['id']}")
            variants[locale] = row

    reciters = []
    for reciter_id, variants in by_id.items():
        if "en" not in variants:
            raise ValueError(f"missing English profile for reciter {reciter_id}")
        base = variants.pop("en")
        translations = {}
        for locale, row in sorted(variants.items()):
            changes = {key: value for key, value in row.items()
                       if key not in ("profile", "retrievedAtMs") and value != base.get(key)}
            if changes:
                translations[locale] = {"profile": row["profile"], **changes}
        base["translations"] = translations
        reciters.append(base)
    return reciters


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("pages", nargs="*")
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[1]
                        / "app/src/main/assets/quranify_reciters.json")
    args = parser.parse_args()
    try:
        sources, expected_ids = (args.pages, None) if args.pages else discover_profiles()
        reciters = collect_profiles(sources)
    except (KeyError, TypeError, ValueError, OSError, ElementTree.ParseError) as error:
        parser.exit(1, f"Quranify: {error}\n")
    ids = {item['id'] for item in reciters}
    if expected_ids is not None and ids != expected_ids:
        parser.exit(1, f"directory mismatch: missing {sorted(expected_ids - ids)}, extra {sorted(ids - expected_ids)}\n")
    reciters.sort(key=lambda item: item['name'].casefold())
    payload = json.dumps({"reciters": reciters}, ensure_ascii=False, indent=2) + "\n"
    with TemporaryDirectory(dir=args.output.parent) as directory:
        snapshot = Path(directory) / "catalog.json"
        snapshot.write_text(payload, encoding="utf-8")
        snapshot.replace(args.output)
    editions = [item for reciter in reciters for item in reciter['moshaf']]
    print(f"{len(reciters)} profiles, {len(editions)} editions, {sum(len(e['recordings']) for e in editions)} recordings")


if __name__ == "__main__":
    main()
