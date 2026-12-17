# /// script
# requires-python = ">=3.11"
# dependencies = [
#   "markdown-it-py",
#   "mdit-py-plugins",
#   "Pillow",
# ]
# ///
"""Static site builder for FMHY for Android."""

from __future__ import annotations

import argparse
from dataclasses import dataclass
from datetime import datetime
from html import escape
import json
import os
from pathlib import Path
import re
import shutil
from string import Template
import subprocess
import sys
from typing import Any
import urllib.error
import urllib.request

from markdown_it import MarkdownIt
from mdit_py_plugins.anchors import anchors_plugin
from PIL import Image

BASE = "/fmhy-android/"
SITE = "https://omeg4-dev.github.io/fmhy-android/"
REPO_URL = "https://github.com/omeg4-dev/fmhy-android"
API_LATEST = "https://api.github.com/repos/omeg4-dev/fmhy-android/releases/latest"

SITE_DIR = Path(__file__).resolve().parent
ROOT_DIR = SITE_DIR.parent
ICONS_DIR = SITE_DIR / "icons"  # Lucide (ISC), see static/LICENSES.txt
TEMPLATES_DIR = SITE_DIR / "templates"
CONTENT_DIR = SITE_DIR / "content"
STATIC_DIR = SITE_DIR / "static"
SHOTS_DIR = SITE_DIR / "shots"
GUIDES_DIR = ROOT_DIR / "guides"
LOGO_SRC = ROOT_DIR / "app/src/main/res/drawable-nodpi/fmhy_logo_hero.png"
README_PATH = ROOT_DIR / "README.md"

MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]
SHOT_NAMES = ("welcome", "search", "section", "check", "browser", "hub", "saved", "look")
PLATES = {
    "section": (0, 420, 1080, 1640),
    "check": (0, 300, 1080, 1460),
    "search": (0, 130, 1080, 1140),
    "browser": (0, 130, 1080, 1560),
    "hub": (0, 140, 1080, 1400),
}
PLATE_REFS = {
    "Wiki and search": ("#plate1", "Plates 1, 3"),
    "Safety and privacy": ("#plate2", "Plate 2"),
    "Browser": ("#plate4", "Plate 4"),
    "What's new and notifications": ("#plate5", "Plate 5"),
}
WHY_ICONS = ("bell", "bookmark-check", "history", "shield-check", "life-buoy", "link", "folder-heart")

GITHUB_MARK_SVG = (
    '<svg class="ico ico-github" viewBox="0 0 24 24" width="16" height="16" '
    'fill="currentColor" aria-hidden="true">'
    '<path d="M12 2a10 10 0 0 0-3.16 19.49c.5.09.68-.22.68-.48v-1.7c-2.78.6-3.37-1.34-3.37-1.34'
    '-.45-1.16-1.1-1.46-1.1-1.46-.9-.62.07-.6.07-.6 1 .07 1.53 1.03 1.53 1.03.9 1.52 2.34 1.08 '
    '2.91.83.09-.65.35-1.08.63-1.33-2.22-.25-4.55-1.11-4.55-4.94 0-1.09.39-1.98 1.03-2.68'
    '-.1-.25-.45-1.27.1-2.64 0 0 .84-.27 2.75 1.02a9.6 9.6 0 0 1 5 0c1.91-1.3 2.75-1.02 '
    '2.75-1.02.55 1.37.2 2.39.1 2.64.64.7 1.03 1.59 1.03 2.68 0 3.84-2.34 4.68-4.57 4.93'
    '.36.31.68.92.68 1.85v2.74c0 .27.18.58.69.48A10 10 0 0 0 12 2Z"/></svg>'
)

TAG_RE = re.compile(r"^v(\d+)\.(\d+)\.(\d+)$")
DIGEST_RE = re.compile(r"^sha256:([0-9a-fA-F]{64})$")
LEADING_NON_ALNUM_RE = re.compile(r"^[^A-Za-z0-9]+")


class ReleaseError(ValueError):
    """Raised when release metadata is missing or invalid."""


@dataclass(frozen=True)
class AssetInfo:
    name: str
    url: str
    size: int
    size_mb: int
    digest: str


@dataclass(frozen=True)
class ReleaseInfo:
    version: str
    label: str
    date: str
    html_url: str
    android: AssetInfo
    bullets: list[str]


def load_icon(name: str, size: int = 20, cls: str = "ico") -> str:
    """Load an inline Lucide SVG icon, stripping license comment and default class."""
    svg_path = ICONS_DIR / f"{name}.svg"
    if not svg_path.exists():
        raise FileNotFoundError(f"Missing icon: {svg_path}")
    raw = svg_path.read_text(encoding="utf-8")
    raw = re.sub(r"<!--.*?-->\s*", "", raw, flags=re.S)
    raw = re.sub(r'\s+class="[^"]*"', "", raw)
    raw = re.sub(r'\s+width="[^"]*"', f' width="{size}"', raw)
    raw = re.sub(r'\s+height="[^"]*"', f' height="{size}"', raw)
    raw = re.sub(r'\s+stroke-width="[^"]*"', ' stroke-width="1.75"', raw)
    raw = raw.replace("<svg", f'<svg class="{escape(cls)}" aria-hidden="true"', 1)
    return " ".join(raw.split())


def github_slug(title: str) -> str:
    """Generate GitHub-style anchor IDs for markdown headings."""
    s = title.strip().lower()
    s = re.sub(r"[^\w\s-]", "", s)
    s = s.replace(" ", "-")
    return s


def make_markdown() -> MarkdownIt:
    md = MarkdownIt("commonmark", {"html": True}).enable("table")
    md.use(anchors_plugin, min_level=1, max_level=6, slug_func=github_slug)
    return md


def replace_arrow_glyph(html_text: str) -> str:
    """Replace U+2192 arrow characters in rendered HTML with the arrow-right SVG."""
    ico = load_icon("arrow-right", size=14, cls="ico ico-inline")
    return html_text.replace("→", ico)


def wrap_tables(html_text: str) -> str:
    """Wrap rendered HTML tables in a horizontal scroll container."""
    return html_text.replace("<table>", '<div class="table-wrap"><table>').replace(
        "</table>", "</table></div>"
    )


def _extract_asset(assets: list[dict[str, Any]], expected_name: str) -> AssetInfo:
    matches = [a for a in assets if isinstance(a, dict) and a.get("name") == expected_name]
    if len(matches) != 1:
        raise ReleaseError(f"Expected exactly 1 asset named {expected_name!r}, found {len(matches)}")
    asset = matches[0]
    url = asset.get("browser_download_url")
    if not isinstance(url, str) or not url.startswith("https://"):
        raise ReleaseError(f"Invalid browser_download_url for {expected_name!r}")
    size = asset.get("size")
    if not isinstance(size, int) or size <= 0:
        raise ReleaseError(f"Invalid size for {expected_name!r}: {size!r}")
    digest_raw = asset.get("digest")
    if not isinstance(digest_raw, str):
        raise ReleaseError(f"Missing digest for {expected_name!r}")
    m = DIGEST_RE.match(digest_raw.strip())
    if not m:
        raise ReleaseError(f"Invalid sha256 digest for {expected_name!r}: {digest_raw!r}")
    return AssetInfo(
        name=expected_name,
        url=url,
        size=size,
        size_mb=round(size / 1_000_000),
        digest=m.group(1).lower(),
    )


def _extract_bullets(body: str) -> list[str]:
    lines = body.replace("\r\n", "\n").split("\n")
    start_idx = None
    for i, line in enumerate(lines):
        if line.strip() == "### What's new":
            start_idx = i + 1
            break
    if start_idx is None:
        raise ReleaseError("Release body missing '### What's new' heading")

    bullets: list[str] = []
    for line in lines[start_idx:]:
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            break
        if not line.startswith("- "):
            break
        cleaned = LEADING_NON_ALNUM_RE.sub("", line[2:].strip())
        if not cleaned or cleaned.startswith("Plus"):
            continue
        bullets.append(cleaned)
        if len(bullets) == 3:
            break

    if not bullets:  # patch releases may list only one or two; none at all means the body changed shape
        raise ReleaseError("Expected at least 1 release bullet under '### What's new', got 0")
    return bullets


def parse_release(data: dict[str, Any]) -> ReleaseInfo:
    """Validate and extract release fields from a GitHub release API object."""
    if not isinstance(data, dict):
        raise ReleaseError("Release JSON root must be an object")

    tag = data.get("tag_name")
    if not isinstance(tag, str):
        raise ReleaseError("Missing tag_name")
    m = TAG_RE.match(tag.strip())
    if not m:
        raise ReleaseError(f"Invalid tag_name {tag!r}; expected vX.Y.Z")
    major, minor, patch = int(m.group(1)), int(m.group(2)), int(m.group(3))
    version = f"{major}.{minor}.{patch}"
    label = version  # always the full version, never shortened

    published_at = data.get("published_at")
    if not isinstance(published_at, str) or not published_at.strip():
        raise ReleaseError("Missing published_at")
    try:
        dt = datetime.fromisoformat(published_at.strip().replace("Z", "+00:00"))
    except ValueError as exc:
        raise ReleaseError(f"Invalid published_at {published_at!r}") from exc
    date_str = f"{dt.day} {MONTHS[dt.month - 1]} {dt.year}"

    html_url = data.get("html_url")
    if not isinstance(html_url, str) or not html_url.startswith("https://"):
        raise ReleaseError(f"Invalid html_url: {html_url!r}")

    assets = data.get("assets")
    if not isinstance(assets, list):
        raise ReleaseError("Missing assets list")
    android = _extract_asset(assets, f"fmhy-{version}-android.apk")

    body = data.get("body")
    if not isinstance(body, str):
        raise ReleaseError("Missing release body")
    bullets = _extract_bullets(body)

    return ReleaseInfo(
        version=version,
        label=label,
        date=date_str,
        html_url=html_url,
        android=android,
        bullets=bullets,
    )


def fetch_release_json(release_json_path: Path | None) -> dict[str, Any]:
    """Load release JSON from file, GITHUB_TOKEN HTTP request, or gh CLI."""
    if release_json_path is not None:
        if not release_json_path.is_file():
            raise ReleaseError(f"Release JSON file not found: {release_json_path}")
        try:
            return json.loads(release_json_path.read_text(encoding="utf-8"))
        except json.JSONDecodeError as exc:
            raise ReleaseError(f"Invalid JSON in {release_json_path}: {exc}") from exc

    token = os.environ.get("GITHUB_TOKEN", "").strip()
    if token:
        req = urllib.request.Request(
            API_LATEST,
            headers={
                "Authorization": f"Bearer {token}",
                "Accept": "application/vnd.github+json",
                "User-Agent": "fmhy-android-site-build",
            },
        )
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except (urllib.error.URLError, json.JSONDecodeError) as exc:
            raise ReleaseError(f"Failed to fetch latest release via GitHub API: {exc}") from exc

    try:
        proc = subprocess.run(
            ["gh", "api", "repos/omeg4-dev/fmhy-android/releases/latest"],
            check=True,
            capture_output=True,
            text=True,
        )
        return json.loads(proc.stdout)
    except (OSError, subprocess.CalledProcessError, json.JSONDecodeError) as exc:
        stderr = getattr(exc, "stderr", "") or ""
        raise ReleaseError(f"Failed to load latest release via gh api: {exc} {stderr}".strip()) from exc


def render_template(name: str, mapping: dict[str, str]) -> str:
    tpl = Template((TEMPLATES_DIR / name).read_text(encoding="utf-8"))
    return tpl.substitute(mapping)


def render_phone_img(shot_name: str, alt: str, *, hero_front: bool = False, eager: bool = False) -> str:
    sizes = "(max-width: 760px) 240px, 320px"
    if hero_front:
        attrs = 'fetchpriority="high"'
    elif eager:  # in the first viewport: never lazy, or it pops in after the page shows
        attrs = 'decoding="async"'
    else:
        attrs = 'loading="lazy" decoding="async"'
    return (
        f'<img src="{BASE}img/raw-{shot_name}-720.webp" '
        f'srcset="{BASE}img/raw-{shot_name}-360.webp 360w, {BASE}img/raw-{shot_name}-720.webp 720w" '
        f'sizes="{sizes}" width="720" height="1600" alt="{escape(alt, quote=True)}" {attrs}>'
    )


def render_plate_img(name: str, alt: str, *, hero: bool = False) -> str:
    left, top, right, bottom = PLATES[name]
    width = right - left
    height = bottom - top
    sizes = "(max-width: 860px) 92vw, 460px"
    extra = ' fetchpriority="high"' if hero else ""
    return (
        f'<img class="plate-img" src="{BASE}img/plate-{name}-1080.webp" '
        f'srcset="{BASE}img/plate-{name}-540.webp 540w, {BASE}img/plate-{name}-1080.webp 1080w" '
        f'sizes="{sizes}" width="{width}" height="{height}" '
        f'alt="{escape(alt, quote=True)}" decoding="async"{extra}>'
    )


def build_why_rows(md: MarkdownIt) -> str:
    lines = [
        ln.strip()
        for ln in (CONTENT_DIR / "why.md").read_text(encoding="utf-8").splitlines()
        if ln.strip().startswith("- ")
    ]
    if len(lines) != 7:
        raise ValueError(f"Expected 7 items in why.md, found {len(lines)}")
    return "\n".join(f'<li class="cmp-item">{md.renderInline(line[2:].strip())}</li>' for line in lines)


def _format_idx_name(title: str) -> str:
    parts = title.split(" and ")
    if len(parts) == 1:
        return title
    return " › ".join([parts[0], *(p[:1].upper() + p[1:] for p in parts[1:])])


def build_features_groups(md: MarkdownIt) -> str:
    text = (CONTENT_DIR / "features.md").read_text(encoding="utf-8")
    sections: list[tuple[str, list[str]]] = []
    cur_title: str | None = None
    cur_items: list[str] = []
    for raw in text.splitlines():
        line = raw.strip()
        if line.startswith("## "):
            if cur_title is not None:
                sections.append((cur_title, cur_items))
            cur_title = line[3:].strip()
            cur_items = []
        elif line.startswith("- ") and cur_title is not None:
            cur_items.append(line[2:].strip())
    if cur_title is not None:
        sections.append((cur_title, cur_items))

    blocks: list[str] = []
    for title, items in sections:
        slug = github_slug(title)
        display_name = _format_idx_name(title)
        ref = PLATE_REFS.get(title)
        if ref:
            href, ref_label = ref
            head_inner = (
                f'<span class="idx-name">{escape(display_name)}</span>'
                f'<span class="idx-dots" aria-hidden="true"></span>'
                f'<a class="idx-ref" href="{escape(href, quote=True)}">{escape(ref_label)}</a>'
            )
        else:
            head_inner = f'<span class="idx-name">{escape(display_name)}</span>'
        lis = "\n".join(f"<li>{md.renderInline(item)}</li>" for item in items)
        blocks.append(
            f'<section class="idx-group" aria-labelledby="idx-{slug}">\n'
            f'  <h3 class="idx-head" id="idx-{slug}">{head_inner}</h3>\n'
            f'  <ul class="idx-list">\n{lis}\n  </ul>\n'
            f"</section>"
        )
    return "\n".join(blocks)


def build_orbot_content(md: MarkdownIt, orbot_img_out: Path) -> tuple[str, str]:
    raw_md = (GUIDES_DIR / "orbot.md").read_text(encoding="utf-8")
    lines = raw_md.splitlines()
    title = "Use FMHY for Android over Tor with Orbot"
    body_lines = lines
    for idx, line in enumerate(lines):
        if line.startswith("# "):
            title = line[2:].strip()
            body_lines = lines[idx + 1 :]
            break

    orbot_img_out.mkdir(parents=True, exist_ok=True)
    img_dims: dict[str, tuple[int, int]] = {}
    for png in sorted((GUIDES_DIR / "images").glob("*.png")):
        with Image.open(png) as im:
            im_rgba = im.convert("RGBA")
            w, h = im_rgba.size
            target_w = 520
            target_h = round(h * target_w / w)
            resized = im_rgba.resize((target_w, target_h), Image.Resampling.LANCZOS)
            out_webp = orbot_img_out / f"{png.stem}.webp"
            resized.save(out_webp, format="WEBP", quality=82, method=6)
            img_dims[png.name] = (260, round(h * 260 / w))

    html_body = md.render("\n".join(body_lines))

    def _rewrite_img(match: re.Match[str]) -> str:
        tag = match.group(0)
        src_m = re.search(r'src="images/([^"]+)"', tag)
        if not src_m:
            return tag
        orig_name = src_m.group(1)
        stem = Path(orig_name).stem
        w, h = img_dims[orig_name]
        alt_m = re.search(r'alt="([^"]*)"', tag)
        alt_text = alt_m.group(1) if alt_m else ""
        return (
            f'<img class="orbot-img" src="{BASE}img/orbot/{stem}.webp" '
            f'width="{w}" height="{h}" alt="{escape(alt_text, quote=True)}" '
            f'loading="lazy" decoding="async">'
        )

    html_body = re.sub(r'<img\s+[^>]*src="images/[^"]+"[^>]*>', _rewrite_img, html_body)
    html_body = re.sub(
        r"<p>\s*(<img class=\"orbot-img\"[^>]+>)\s*(?:&nbsp;|\s)*(<img class=\"orbot-img\"[^>]+>)\s*</p>",
        r'<div class="orbot-shots">\1\2</div>',
        html_body,
    )
    html_body = wrap_tables(html_body)
    return title, html_body


def prepare_images(out_dir: Path) -> None:
    img_dir = out_dir / "img"
    img_dir.mkdir(parents=True, exist_ok=True)

    for shot in SHOT_NAMES:
        src = SHOTS_DIR / f"raw-{shot}.png"
        with Image.open(src) as im:
            rgb = im.convert("RGB")
            for width in (360, 720):
                height = round(rgb.height * width / rgb.width)
                resized = rgb.resize((width, height), Image.Resampling.LANCZOS)
                resized.save(img_dir / f"raw-{shot}-{width}.webp", format="WEBP", quality=82, method=6)

    for name, box in PLATES.items():
        src = SHOTS_DIR / f"raw-{name}.png"
        with Image.open(src) as im:
            cropped = im.convert("RGB").crop(box)
            cropped.save(img_dir / f"plate-{name}-1080.webp", format="WEBP", quality=82, method=6)
            half_h = round(cropped.height * 540 / cropped.width)
            half = cropped.resize((540, half_h), Image.Resampling.LANCZOS)
            half.save(img_dir / f"plate-{name}-540.webp", format="WEBP", quality=82, method=6)

    with Image.open(LOGO_SRC) as logo:
        rgba = logo.convert("RGBA")
        rgba.resize((112, 112), Image.Resampling.LANCZOS).save(
            img_dir / "logo.webp", format="WEBP", quality=86, method=6
        )
        rgba.resize((32, 32), Image.Resampling.LANCZOS).save(out_dir / "favicon-32.png", format="PNG")
        rgba.resize((180, 180), Image.Resampling.LANCZOS).save(out_dir / "apple-touch-icon.png", format="PNG")
        rgba.save(out_dir / "favicon.ico", format="ICO", sizes=[(16, 16), (32, 32)])


def sync_readme_privacy() -> None:
    privacy_text = (CONTENT_DIR / "privacy.md").read_text(encoding="utf-8").strip()
    readme = README_PATH.read_text(encoding="utf-8")
    pattern = re.compile(r"(<!-- privacy:start -->)(.*?)(<!-- privacy:end -->)", re.S)
    if not pattern.search(readme):
        raise ValueError("README.md is missing <!-- privacy:start --> / <!-- privacy:end --> markers")
    updated = pattern.sub(rf"\1\n{privacy_text}\n\3", readme, count=1)
    README_PATH.write_text(updated, encoding="utf-8")


def render_page(
    *,
    title: str,
    description: str,
    rel_path: str,
    nav_current: str,
    main_html: str,
    release: ReleaseInfo,
) -> str:
    arrow_up_right = load_icon("arrow-up-right", size=14, cls="ico ico-ext")
    canonical = SITE + rel_path.lstrip("/")
    return render_template(
        "base.html",
        {
            "base": BASE,
            "site": SITE,
            "repo_url": REPO_URL,
            "title": escape(title),
            "description": escape(description, quote=True),
            "canonical": escape(canonical, quote=True),
            "og_image": f"{SITE}og.png",
            "nav_features_current": ' aria-current="page"' if nav_current == "features" else "",
            "nav_install_current": ' aria-current="page"' if nav_current == "install" else "",
            "nav_privacy_current": ' aria-current="page"' if nav_current == "privacy" else "",
            "github_mark": GITHUB_MARK_SVG,
            "main_content": main_html,
            "version": release.version,
            "android_url": escape(release.android.url, quote=True),
            "arrow_up_right": arrow_up_right,
            "ico_download_sm": load_icon("download", size=16, cls="ico"),
        },
    )


def build_site(release: ReleaseInfo, out_dir: Path, *, sync_readme: bool = False) -> None:
    if sync_readme:
        sync_readme_privacy()

    tmp_out = out_dir.parent / f".{out_dir.name}.tmp"
    if tmp_out.exists():
        shutil.rmtree(tmp_out)
    tmp_out.mkdir(parents=True, exist_ok=True)

    md = make_markdown()

    # Copy static assets
    static_out = tmp_out / "static"
    static_out.mkdir(parents=True, exist_ok=True)
    for item in ("site.css", "site.js", "LICENSES.txt"):
        shutil.copy2(STATIC_DIR / item, static_out / item)
    shutil.copytree(STATIC_DIR / "fonts", static_out / "fonts")
    shutil.copy2(STATIC_DIR / "og.png", tmp_out / "og.png")

    # Images & favicons
    prepare_images(tmp_out)

    ico_arrow_right = load_icon("arrow-right", size=16, cls="ico")
    ico_arrow_up_right = load_icon("arrow-up-right", size=14, cls="ico")
    ico_download = load_icon("download", size=20, cls="ico")
    ico_check = load_icon("check", size=16, cls="ico ico-check")
    ico_coffee = load_icon("coffee", size=20, cls="ico")
    ico_heart = load_icon("heart", size=20, cls="ico")

    # Home page
    bullets_html = "\n".join(f"<li>{escape(b)}</li>" for b in release.bullets)
    home_main = render_template(
        "index.html",
        {
            "base": BASE,
            "repo_url": REPO_URL,
            "version": release.version,
            "label": release.label,
            "date": release.date,
            "html_url": escape(release.html_url, quote=True),
            "android_url": escape(release.android.url, quote=True),
            "android_size_mb": str(release.android.size_mb),
            "ico_arrow_right": ico_arrow_right,
            "ico_arrow_up_right": ico_arrow_up_right,
            "ico_download": ico_download,
            "ico_check": ico_check,
            "ico_coffee": ico_coffee,
            "ico_heart": ico_heart,
            "hero_front_img": render_phone_img(
                "welcome", "FMHY home screen with the wiki sections", hero_front=True
            ),
            "hero_back_img": render_phone_img("search", "Search results for stremo", eager=True),
            "shot_section": render_phone_img("section", "Wiki section view showing sites and stars"),
            "shot_search": render_phone_img("search", "Search results for stremo"),
            "shot_check": render_phone_img("check", "Link Checker showing FMHY status and redirects"),
            "shot_browser": render_phone_img("browser", "Built-in browser with FMHY badge and ad blocking"),
            "shot_hub": render_phone_img("hub", "What's new activity hub showing added and starred sites"),
            "plate_section_img": render_plate_img(
                "section",
                "The Streaming section in the app: starred sites, a +1 badge and the section header with 246 sites",
                hero=True,
            ),
            "plate_check_img": render_plate_img(
                "check",
                "The Link Checker on stremio.com: Starred on FMHY, its FMHY list path and one redirect",
            ),
            "plate_search_img": render_plate_img(
                "search",
                "Search results for stremo: Stremio, starred, under Android Streaming",
            ),
            "plate_browser_img": render_plate_img(
                "browser",
                "The built-in browser on privacyguides.org with the FMHY status badge and the page's block count",
            ),
            "plate_hub_img": render_plate_img(
                "hub",
                "What's new for the last 7 days: time filters, the Following filter and counts of new, starred and removed sites",
            ),
            "new_bullets": bullets_html,
            "why_rows": build_why_rows(md),
            "features_groups": build_features_groups(md),
        },
    )
    home_html = render_page(
        title="FMHY for Android",
        description="Searchable, offline and safer to browse. All 22,000+ sites from FMHY, on your phone.",
        rel_path="",
        nav_current="home",
        main_html=home_main,
        release=release,
    )
    (tmp_out / "index.html").write_text(home_html, encoding="utf-8")

    # Install page
    which_md = (
        "| File ends in | For | Wiki included | In-app updates |\n"
        "|---|---|---|---|\n"
        "| `-android.apk` | Everyone | Yes, works offline right away | Yes |\n"
        "| `-fdroid.apk` | F-Droid (listing pending) | No, downloaded at first launch | No, F-Droid handles them |\n\n"
        'Both are built from the same source and signed with the same key. If **Settings → App updates** '
        'says "Updates come from the app store on this build.", you have the F-Droid build: install '
        "the `-android.apk` over it once and nothing is lost."
    )
    which_html = replace_arrow_glyph(wrap_tables(md.render(which_md)))
    install_main = render_template(
        "install.html",
        {
            "base": BASE,
            "version": release.version,
            "date": release.date,
            "android_name": escape(release.android.name),
            "android_url": escape(release.android.url, quote=True),
            "android_size_mb": str(release.android.size_mb),
            "android_digest": release.android.digest,
            "ico_download": ico_download,
            "ico_arrow_right": ico_arrow_right,
            "which_html": which_html,
        },
    )
    install_html = render_page(
        title="Install · FMHY for Android",
        description="Download and install FMHY for Android on Android 8.0 or newer, verify SHA-256 checksums, or set up Tor with Orbot.",
        rel_path="install/",
        nav_current="install",
        main_html=install_main,
        release=release,
    )
    (tmp_out / "install").mkdir(parents=True, exist_ok=True)
    (tmp_out / "install/index.html").write_text(install_html, encoding="utf-8")

    # Orbot page
    orbot_title, orbot_body = build_orbot_content(md, tmp_out / "img/orbot")
    orbot_main = render_template(
        "orbot.html",
        {
            "base": BASE,
            "orbot_title": escape(orbot_title),
            "orbot_body": orbot_body,
            "ico_arrow_right": ico_arrow_right,
        },
    )
    orbot_html = render_page(
        title="Tor setup · FMHY for Android",
        description="Send all FMHY for Android tabs, sync, downloads and update checks through the Tor network with Orbot.",
        rel_path="install/orbot/",
        nav_current="install",
        main_html=orbot_main,
        release=release,
    )
    (tmp_out / "install/orbot").mkdir(parents=True, exist_ok=True)
    (tmp_out / "install/orbot/index.html").write_text(orbot_html, encoding="utf-8")

    # Privacy page
    privacy_md = (CONTENT_DIR / "privacy.md").read_text(encoding="utf-8")
    privacy_body = replace_arrow_glyph(wrap_tables(md.render(privacy_md)))
    privacy_main = render_template(
        "privacy.html",
        {
            "privacy_body": privacy_body,
        },
    )
    privacy_html = render_page(
        title="Privacy · FMHY for Android",
        description="No account, no analytics and no backend of its own. Everything FMHY for Android connects to.",
        rel_path="privacy/",
        nav_current="privacy",
        main_html=privacy_main,
        release=release,
    )
    (tmp_out / "privacy").mkdir(parents=True, exist_ok=True)
    (tmp_out / "privacy/index.html").write_text(privacy_html, encoding="utf-8")

    # 404 page
    not_found_main = render_template("404.html", {"base": BASE})
    not_found_html = render_page(
        title="Page not found · FMHY for Android",
        description="This page doesn't exist.",
        rel_path="404.html",
        nav_current="",
        main_html=not_found_main,
        release=release,
    )
    (tmp_out / "404.html").write_text(not_found_html, encoding="utf-8")

    # robots.txt and sitemap.xml
    (tmp_out / "robots.txt").write_text(
        f"User-agent: *\nAllow: /\nSitemap: {SITE}sitemap.xml\n",
        encoding="utf-8",
    )
    sitemap_urls = [
        SITE,
        f"{SITE}install/",
        f"{SITE}install/orbot/",
        f"{SITE}privacy/",
    ]
    sitemap_entries = "\n".join(f"  <url><loc>{u}</loc></url>" for u in sitemap_urls)
    (tmp_out / "sitemap.xml").write_text(
        '<?xml version="1.0" encoding="UTF-8"?>\n'
        '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
        f"{sitemap_entries}\n"
        "</urlset>\n",
        encoding="utf-8",
    )

    if out_dir.exists():
        shutil.rmtree(out_dir)
    out_dir.parent.mkdir(parents=True, exist_ok=True)
    tmp_out.rename(out_dir)

    # Preview symlink: site/_preview/fmhy-android -> ../_out (or relative path to out_dir)
    preview_dir = SITE_DIR / "_preview"
    preview_dir.mkdir(parents=True, exist_ok=True)
    preview_link = preview_dir / "fmhy-android"
    if preview_link.is_symlink() or preview_link.exists():
        preview_link.unlink()
    rel_target = os.path.relpath(out_dir.resolve(), preview_dir.resolve())
    preview_link.symlink_to(rel_target)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Build the FMHY for Android static website.")
    parser.add_argument("--release-json", type=Path, help="Path to GitHub release REST JSON file")
    parser.add_argument("--sync-readme", action="store_true", help="Sync site/content/privacy.md into README.md")
    parser.add_argument("--out", type=Path, default=SITE_DIR / "_out", help="Output directory (default: site/_out)")
    args = parser.parse_args(argv)

    try:
        raw = fetch_release_json(args.release_json)
        release = parse_release(raw)
    except ReleaseError as exc:
        print(f"error: {exc}", file=sys.stderr)
        return 1

    build_site(release, args.out, sync_readme=args.sync_readme)
    print(f"Built {release.version} -> {args.out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
