"""Create deterministic, test-only generated assets when live catalogues are absent."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GENERATED = ROOT / "generated"
AYAZ = ROOT / "ayaz"


def create_ayaz_fixture() -> None:
    target = GENERATED / "AyazEda-TV.html"
    if target.is_file() and target.stat().st_size >= 10_000:
        return

    channels = []
    streams = {}
    for index in range(125):
        channel_id = f"fixture-{index}.tr"
        channels.append([
            channel_id,
            f"Fixture Channel {index:03d}",
            "TR" if index < 25 else "GB",
            ["news" if index % 2 else "general"],
            int(index < 25),
            "",
            "",
        ])
        streams[channel_id] = [[f"https://example.invalid/{channel_id}.m3u8", "360p"]]

    catalog = {
        "date": "test-fixture",
        "playlistDate": "test-fixture",
        "approved": [],
        "channels": channels,
        "streams": streams,
        "youtube": {},
        "playlistSources": [],
    }
    template = (AYAZ / "index.template.html").read_text()
    html = template.replace(
        "__CATALOG__", json.dumps(catalog, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c")
    ).replace("__HLS__", "/* Test fixture: no player library or stream is loaded. */")
    GENERATED.mkdir(parents=True, exist_ok=True)
    target.write_text(html)


def create_radio_fixture() -> None:
    target = GENERATED / "RadioStations.json"
    if target.is_file() and target.stat().st_size:
        return

    from importlib.util import module_from_spec, spec_from_file_location

    spec = spec_from_file_location("radio_fetch", ROOT / "radio" / "fetch_catalog.py")
    if spec is None or spec.loader is None:
        raise RuntimeError("Cannot load radio fixture schema")
    module = module_from_spec(spec)
    spec.loader.exec_module(module)
    stations = []
    for index in range(60):
        country = "TR" if index < 12 else "GB"
        station_id = (
            module.REFERENCE["id"]
            if index == 0
            else f"test-radio-{country.lower()}-{index}"
        )
        stations.append({
            "id": station_id,
            "name": f"Test Radio {index:02d}",
            "country": country,
            "url": f"https://example.invalid/radio/{index}.mp3",
            "logo": "",
            "codec": "MP3",
            "bitrate": 128,
            "hls": False,
            "tags": ["test"],
        })
    GENERATED.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps({
        "updated": 0,
        "stations": stations,
        "fixture": True,
    }))


create_ayaz_fixture()
create_radio_fixture()
print("Prepared deterministic test-only AYAZ and radio fixtures.")
