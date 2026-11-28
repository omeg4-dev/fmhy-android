# Third-party assets

## Icons (`app/src/main/res/drawable/ic_link_*`, `ic_platform_*`, `ic_marker_*`)
The same icons fmhy.net uses, fetched from [Iconify](https://iconify.design) (SVG sources in
`tools/icons-src/`, converted with `tools/svg2vd.py`).

| Icons | Set | Licence |
|---|---|---|
| Discord, GitHub, GitLab, X, Bluesky | Carbon (IBM) | Apache-2.0 |
| Source code | Gravity UI | MIT |
| Telegram, Reddit, Mastodon | Material Design Icons (Pictogrammers) | Apache-2.0 |
| Tor, iOS, Docker | Simple Icons | CC0-1.0 |
| Windows, macOS | Qlementine Icons | MIT |
| Linux | Fluent UI MDL2 (Microsoft) | MIT |
| Android | Material Symbols (Google) | Apache-2.0 |
| Web (globe) | Fluent UI System Icons (Microsoft) | MIT |
| ⭐ 🌟 🌐 🔁 markers | Twemoji (Twitter / jdecked) | CC-BY 4.0 |

Brand logos are trademarks of their owners and are used only to label links.

## FMHY logo (`ic_launcher_*`, `fmhy_logo.png`)
From [fmhy/edit](https://github.com/fmhy/edit) `docs/public/` (`pwa_icon.png`, `fmhy.ico`).
Modified: the glow is redrawn and the logo is resized for adaptive icons, notification and widget variants (`tools/make_icons.py`).

## FMHY-SafeGuard (`core/data/src/main/kotlin/io/github/omeg4dev/fmhy/data/safety/SafeGuard.kt`)
Ported from [FMHY-SafeGuard](https://github.com/fmhy/FMHY-SafeGuard) (`src/js/catalogue.js`, `resources.js`, `config.js`, `site-metadata.js`), licensed under GPL-3.0.

## Scriptlets (`app/src/main/assets/scriptlets/*`)
Ported from [uBlock Origin](https://github.com/gorhill/uBlock) (`src/js/resources/*`), GPL-3.0.


## Semantic search model (GitHub build: `assets/embed/model.onnx`, `vocab.txt`)
[BAAI/bge-small-en-v1.5](https://huggingface.co/BAAI/bge-small-en-v1.5), MIT, int8-quantized ONNX export from
[Xenova/bge-small-en-v1.5](https://huggingface.co/Xenova/bge-small-en-v1.5). Fetched and checksum-verified at build
time by `:core:data:fetchEmbedModel`; not stored in the repository. Run with
[ONNX Runtime](https://github.com/microsoft/onnxruntime), MIT.
