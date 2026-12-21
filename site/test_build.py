"""Tests for release JSON parsing in site/build.py."""

import copy
import json
from pathlib import Path
import pytest

from build import ReleaseError, build_site, parse_release

FIXTURE = Path(__file__).resolve().parent / "tests/release-1.5.0.json"


def _load_fixture() -> dict:
    return json.loads(FIXTURE.read_text(encoding="utf-8"))


def test_real_release_1_5_0() -> None:
    rel = parse_release(_load_fixture())
    assert rel.version == "1.5.0"
    assert rel.label == "1.5.0"
    assert rel.date == "5 Dec 2026"
    assert rel.html_url == "https://github.com/omeg4-dev/fmhy-android/releases/tag/v1.5.0"

    assert rel.android.size_mb == 15
    assert rel.android.digest == "d345e5d0f3989a79782e8c61b70eaec3ddb8e13cbe4df436c66308f47932a3e3"
    assert (
        rel.android.url
        == "https://github.com/omeg4-dev/fmhy-android/releases/download/v1.5.0/fmhy-1.5.0-android.apk"
    )

    assert rel.bullets == [
        "Smart search finds sites by meaning with an opt-in 6.9 MB download",
        "Link Checker shows live steps, redirect hops and VirusTotal results",
        "Downloads scan inside ZIP/APK files and combine VirusTotal and Hybrid Analysis",
    ]


def test_patch_tag_label() -> None:
    data = copy.deepcopy(_load_fixture())
    data["tag_name"] = "v1.5.1"
    for asset in data["assets"]:
        asset["name"] = asset["name"].replace("1.5.0", "1.5.1")
        asset["browser_download_url"] = asset["browser_download_url"].replace("1.5.0", "1.5.1")
    rel = parse_release(data)
    assert rel.version == "1.5.1"
    assert rel.label == "1.5.1"


def test_missing_android_asset_raises() -> None:
    data = copy.deepcopy(_load_fixture())
    data["assets"] = [a for a in data["assets"] if "-android.apk" not in a["name"]]
    with pytest.raises(ReleaseError, match=r"fmhy-1\.5\.0-android\.apk"):
        parse_release(data)


def test_missing_whats_new_heading_raises() -> None:
    data = copy.deepcopy(_load_fixture())
    data["body"] = "Just a release body without the expected heading.\n- First item\n- Second item\n- Third item\n"
    with pytest.raises(ReleaseError, match="What's new"):
        parse_release(data)


def test_patch_release_with_two_bullets() -> None:
    data = json.loads((Path(__file__).parent / "tests" / "release-1.5.1.json").read_text(encoding="utf-8"))
    rel = parse_release(data)
    assert rel.label == "1.5.1"
    assert rel.bullets == [
        "Backticks no longer show around passwords in site descriptions",
        "Site paths no longer show the section name twice",
    ]


def test_no_bullets_raises() -> None:
    data = copy.deepcopy(_load_fixture())
    data["body"] = "Summary.\n\n### What's new\n\n### Details\n- x\n"
    with pytest.raises(ReleaseError, match="at least 1"):
        parse_release(data)


def test_sticky_tour_markup_and_no_plates(tmp_path: Path) -> None:
    rel = parse_release(_load_fixture())
    out_dir = tmp_path / "_out"
    build_site(rel, out_dir)
    index_html = (out_dir / "index.html").read_text(encoding="utf-8")

    assert index_html.count('class="chapter ') == 5
    stage_start = index_html.index('<div class="tour-phone">')
    stage_end = index_html.index("</div>", stage_start)
    stage_block = index_html[stage_start:stage_end]
    assert stage_block.count("<img") == 5

    lowered = index_html.lower()
    assert "plate" not in lowered
    assert "leader" not in lowered
    assert 'class="pin"' not in lowered
