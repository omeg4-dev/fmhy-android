# /// script
# requires-python = ">=3.11"
# dependencies = []
# ///
"""Stdlib-only validator for the built static website in site/_out/."""

from __future__ import annotations

from html import unescape
from html.parser import HTMLParser
from pathlib import Path
import re
import sys
from urllib.parse import unquote

BASE = "/fmhy-android/"
SITE_DIR = Path(__file__).resolve().parent
README_PATH = SITE_DIR.parent / "README.md"
PRIVACY_MD_PATH = SITE_DIR / "content/privacy.md"

PAGES = (
    "index.html",
    "install/index.html",
    "install/orbot/index.html",
    "privacy/index.html",
    "404.html",
)
SHOTS = ("welcome", "search", "section", "check", "browser", "hub", "saved", "look")
ORBOT_IMGS = (
    "fmhy-connection-details.webp",
    "fmhy-home-icon.webp",
    "fmhy-proxy-dialog.webp",
    "fmhy-tor-check.webp",
    "orbot-connected.webp",
)
REQUIRED_FILES = (
    *PAGES,
    "robots.txt",
    "sitemap.xml",
    "static/site.css",
    "static/site.js",
    "static/LICENSES.txt",
    "static/fonts/newsreader-regular-latin.woff2",
    "static/fonts/newsreader-semibold-latin.woff2",
    "static/fonts/OFL.txt",
    "img/logo.webp",
    *[f"img/raw-{s}-{w}.webp" for s in SHOTS for w in (360, 720)],
    *[f"img/orbot/{name}" for name in ORBOT_IMGS],
    "favicon.ico",
    "favicon-32.png",
    "apple-touch-icon.png",
    "og.png",
)

FORBIDDEN_WORDS_RE = re.compile(r"\b(undefined|NaN|null|None|lorem)\b")
APK_HREF_RE = re.compile(
    r"^https://github\.com/omeg4-dev/fmhy-android/releases/download/"
    r"v(\d+\.\d+\.\d+)/fmhy-\1-android\.apk$"
)
EMOJI_RE = re.compile(r"[\U0001F000-\U0001FAFF\u2600-\u27BF\uFE0F]")


class PageParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__(convert_charrefs=False)
        self.html_lang: str | None = None
        self.ids: set[str] = set()
        self.links: list[tuple[str, str, dict[str, str]]] = []
        self.images: list[dict[str, str]] = []
        self.h1_count = 0
        self.titles: list[str] = []
        self.meta_desc: list[str] = []
        self.canonicals: list[str] = []
        self.og_images: list[str] = []
        self.download_apks: list[tuple[str, str]] = []

        self._skip_depth = 0
        self._in_title = False
        self._title_buf: list[str] = []
        self._in_dl_apk = False
        self._dl_href = ""
        self._dl_buf: list[str] = []
        self._visible_parts: list[str] = []

    def handle_starttag(self, tag: str, attrs_list: list[tuple[str, str | None]]) -> None:
        attrs = {k: (v if v is not None else "") for k, v in attrs_list}
        if attrs.get("id"):
            self.ids.add(attrs["id"])

        if tag == "html":
            self.html_lang = attrs.get("lang")
        elif tag in ("script", "style"):
            self._skip_depth += 1
        elif tag == "title":
            self._in_title = True
            self._title_buf = []
        elif tag == "h1":
            self.h1_count += 1
        elif tag == "meta":
            name = attrs.get("name", "").lower()
            prop = attrs.get("property", "").lower()
            content = attrs.get("content", "")
            if name == "description" and content:
                self.meta_desc.append(content)
            if prop == "og:image" and content:
                self.og_images.append(content)
        elif tag == "link":
            rel = attrs.get("rel", "").lower().split()
            href = attrs.get("href", "")
            if "canonical" in rel and href:
                self.canonicals.append(href)
            if href:
                self.links.append((tag, "href", attrs))
        elif tag == "a":
            href = attrs.get("href", "")
            if href:
                self.links.append((tag, "href", attrs))
            classes = attrs.get("class", "").split()
            if "download-apk" in classes:
                self._in_dl_apk = True
                self._dl_href = href
                self._dl_buf = []
        elif tag == "img":
            self.images.append(attrs)
            if attrs.get("src"):
                self.links.append((tag, "src", attrs))
            if attrs.get("srcset"):
                self.links.append((tag, "srcset", attrs))
        else:
            for attr in ("src", "srcset", "href"):
                if attrs.get(attr):
                    self.links.append((tag, attr, attrs))

    def handle_endtag(self, tag: str) -> None:
        if tag in ("script", "style") and self._skip_depth > 0:
            self._skip_depth -= 1
        elif tag == "title" and self._in_title:
            self._in_title = False
            self.titles.append("".join(self._title_buf).strip())
        elif tag == "a" and self._in_dl_apk:
            self._in_dl_apk = False
            self.download_apks.append((self._dl_href, " ".join("".join(self._dl_buf).split())))

    def handle_data(self, data: str) -> None:
        if self._in_title:
            self._title_buf.append(data)
        if self._in_dl_apk:
            self._dl_buf.append(data)
        if self._skip_depth == 0:
            self._visible_parts.append(data)

    def handle_entityref(self, name: str) -> None:
        self.handle_data(unescape(f"&{name};"))

    def handle_charref(self, name: str) -> None:
        self.handle_data(unescape(f"&#{name};"))

    @property
    def visible_text(self) -> str:
        return " ".join("".join(self._visible_parts).split())


def parse_pages(out_dir: Path) -> dict[str, PageParser]:
    parsed: dict[str, PageParser] = {}
    for rel in PAGES:
        p = out_dir / rel
        if not p.is_file():
            continue
        parser = PageParser()
        parser.feed(p.read_text(encoding="utf-8"))
        parser.close()
        parsed[rel] = parser
    return parsed


def _resolve_internal(out_dir: Path, url_path: str) -> tuple[str, Path] | None:
    if not url_path.startswith(BASE):
        return None
    rel = unquote(url_path[len(BASE) :])
    if not rel or rel.endswith("/"):
        rel = rel + "index.html"
    target = out_dir / rel
    return rel, target


def run_checks(out_dir: Path) -> list[tuple[str, bool, str]]:
    results: list[tuple[str, bool, str]] = []
    parsed = parse_pages(out_dir)

    # 1. files
    missing = [f for f in REQUIRED_FILES if not (out_dir / f).is_file()]
    results.append(
        ("files", not missing, f"missing: {', '.join(missing)}" if missing else f"{len(REQUIRED_FILES)} files present")
    )

    # 2. links
    link_errors: list[str] = []
    for rel_page, p in parsed.items():
        for tag, attr, attrs in p.links:
            if tag == "link" and "canonical" in attrs.get("rel", "").lower().split():
                continue
            val = attrs[attr].strip()
            urls = (
                [part.strip().split()[0] for part in val.split(",") if part.strip()]
                if attr == "srcset"
                else [val]
            )
            for u in urls:
                if u.startswith(("http://", "https://")):
                    continue
                if u.startswith("#"):
                    frag = u[1:]
                    if frag and frag not in p.ids:
                        link_errors.append(f"{rel_page}: missing fragment #{frag}")
                    continue
                if u.startswith(BASE):
                    path_part, _, frag = u.partition("#")
                    path_part = path_part.split("?", 1)[0]
                    resolved = _resolve_internal(out_dir, path_part)
                    if resolved is None or not resolved[1].is_file():
                        link_errors.append(f"{rel_page}: broken internal URL {u}")
                    elif frag:
                        target_rel = resolved[0]
                        target_page = parsed.get(target_rel)
                        if target_page is None or frag not in target_page.ids:
                            link_errors.append(f"{rel_page}: missing target fragment {u}")
                    continue
                link_errors.append(f"{rel_page}: disallowed relative URL {u!r}")
    results.append(("links", not link_errors, "; ".join(link_errors[:5])))

    # 3. external
    ext_errors: list[str] = []
    for rel_page, p in parsed.items():
        for tag, attr, attrs in p.links:
            if tag == "a" and attr == "href":
                continue
            if tag == "link" and "canonical" in attrs.get("rel", "").lower().split():
                continue
            val = attrs[attr].strip()
            if re.search(r"(https?://|//)", val):
                ext_errors.append(f"{rel_page}: external URL in <{tag} {attr}={val!r}>")
    for css_file in sorted((out_dir / "static").glob("*.css")):
        css_text = css_file.read_text(encoding="utf-8")
        for m in re.finditer(r"url\(\s*['\"]?([^)'\"]+)|@import\s+['\"]([^'\"]+)", css_text):
            target = (m.group(1) or m.group(2) or "").strip()
            if target.startswith(("http://", "https://", "//")):
                ext_errors.append(f"{css_file.name}: external CSS URL {target!r}")
    results.append(("external", not ext_errors, "; ".join(ext_errors[:5])))

    # 4. images
    img_errors: list[str] = []
    for rel_page, p in parsed.items():
        for img in p.images:
            missing_attrs = [a for a in ("alt", "width", "height") if a not in img]
            if missing_attrs:
                img_errors.append(f"{rel_page}: img {img.get('src', '')} missing {','.join(missing_attrs)}")
    results.append(("images", not img_errors, "; ".join(img_errors[:5])))

    # 5. text
    text_errors: list[str] = []
    for rel_page, p in parsed.items():
        vis = p.visible_text
        if m := FORBIDDEN_WORDS_RE.search(vis):
            text_errors.append(f"{rel_page}: forbidden word {m.group(0)!r}")
        text_errors.extend(f"{rel_page}: forbidden token {tok!r}" for tok in ("{{", "}}", "→") if tok in vis)
    results.append(("text", not text_errors, "; ".join(text_errors[:5])))

    # 6. head
    head_errors: list[str] = []
    for rel_page in PAGES:
        p = parsed.get(rel_page)
        if p is None:
            head_errors.append(f"{rel_page}: missing")
            continue
        if p.h1_count != 1:
            head_errors.append(f"{rel_page}: expected 1 h1, found {p.h1_count}")
        if p.html_lang != "en":
            head_errors.append(f"{rel_page}: html lang={p.html_lang!r}")
        if not p.titles or not p.titles[0]:
            head_errors.append(f"{rel_page}: missing title")
        if not p.meta_desc:
            head_errors.append(f"{rel_page}: missing meta description")
        if not p.canonicals:
            head_errors.append(f"{rel_page}: missing canonical")
        if not p.og_images:
            head_errors.append(f"{rel_page}: missing og:image")
    home = parsed.get("index.html")
    if home is None or not home.download_apks:
        head_errors.append("index.html: missing a.download-apk")
    else:
        for href, text in home.download_apks:
            if not APK_HREF_RE.match(href):
                head_errors.append(f"index.html: bad download-apk href {href!r}")
            if "MB" not in text:
                head_errors.append(f"index.html: download-apk missing MB in text {text!r}")
    results.append(("head", not head_errors, "; ".join(head_errors[:5])))

    # 7. readme-privacy
    readme_err = ""
    if not README_PATH.is_file() or not PRIVACY_MD_PATH.is_file():
        readme_err = "missing README.md or site/content/privacy.md"
    else:
        readme_text = README_PATH.read_text(encoding="utf-8")
        m = re.search(r"<!-- privacy:start -->(.*?)<!-- privacy:end -->", readme_text, re.S)
        if not m:
            readme_err = "README.md missing privacy markers"
        else:
            readme_block = m.group(1).strip()
            privacy_block = PRIVACY_MD_PATH.read_text(encoding="utf-8").strip()
            if readme_block != privacy_block:
                readme_err = "README privacy block differs from site/content/privacy.md"
    results.append(("readme-privacy", not readme_err, readme_err))

    # 8. no-feed
    feed_errors: list[str] = []
    if (out_dir / "history").exists():
        feed_errors.append("history/ present in _out")
    if (out_dir / ".nojekyll").exists():
        feed_errors.append(".nojekyll present in _out")
    results.append(("no-feed", not feed_errors, "; ".join(feed_errors)))

    # 9. budget
    home_file = out_dir / "index.html"
    css_file = out_dir / "static/site.css"
    js_file = out_dir / "static/site.js"
    font1 = out_dir / "static/fonts/newsreader-regular-latin.woff2"
    font2 = out_dir / "static/fonts/newsreader-semibold-latin.woff2"
    if all(p.is_file() for p in (home_file, css_file, js_file, font1, font2)) and home is not None:
        core_bytes = home_file.stat().st_size + css_file.stat().st_size + js_file.stat().st_size
        img_srcs = {img["src"] for img in home.images if img.get("src", "").startswith(BASE)}
        img_bytes = 0
        for s in img_srcs:
            res = _resolve_internal(out_dir, s)
            if res and res[1].is_file():
                img_bytes += res[1].stat().st_size
        total_bytes = core_bytes + font1.stat().st_size + font2.stat().st_size + img_bytes
        ok_budget = core_bytes <= 100 * 1024 and total_bytes <= int(1.5 * 1024 * 1024)
        detail = f"core={core_bytes / 1024:.1f}KB (<=100KB), total={total_bytes / 1024:.1f}KB (<=1536KB)"
        results.append(("budget", ok_budget, detail))
    else:
        results.append(("budget", False, "missing core files"))

    # 10. emoji
    emoji_errors: list[str] = []
    for p_file in list(out_dir.rglob("*.html")) + list(out_dir.rglob("*.css")):
        txt = p_file.read_text(encoding="utf-8")
        if m := EMOJI_RE.search(txt):
            emoji_errors.append(f"{p_file.relative_to(out_dir)}: emoji U+{ord(m.group(0)):04X}")
    results.append(("emoji", not emoji_errors, "; ".join(emoji_errors[:5])))

    return results


def main(argv: list[str] | None = None) -> int:
    if len(argv or sys.argv[1:]) != 1:
        print("usage: check.py OUT_DIR", file=sys.stderr)
        return 2
    out_dir = Path((argv or sys.argv[1:])[0])
    if not out_dir.is_dir():
        print(f"FAIL files: output directory not found: {out_dir}")
        return 1

    results = run_checks(out_dir)
    failed = False
    for name, ok, detail in results:
        if ok:
            print(f"PASS {name}" + (f" ({detail})" if name == "budget" else ""))
        else:
            print(f"FAIL {name}: {detail}")
            failed = True
    return 1 if failed else 0


if __name__ == "__main__":
    raise SystemExit(main())
