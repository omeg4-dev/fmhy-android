No account, no analytics and no backend of its own. Everything the app connects to:

- **The wiki:** FMHY's public GitHub repository [fmhy/edit](https://github.com/fmhy/edit) (jsDelivr as a fallback), FMHY SafeGuard, the filter lists, fmhy.net for NEW badges, and the change history from [fmhy-tracker](https://fmhy-tracker.pages.dev/) and a static file on this repository's GitHub Pages. All of it is parsed on your phone.
- **Update checks:** this repository's GitHub releases, on the GitHub build. Switch them off under Settings → App updates.
- **Connection details:** the VPN and Tor status asks `am.i.mullvad.net` which IP address sites see.
- **Only if you turn them on:** VirusTotal and Hybrid Analysis (with your own keys), the Smart search model download from this repository's releases, and FMHY X sync, which sends saved sites and folder names to x.fmhy.bid (mirror d.fmhy.bid). Notes and adult-section saves never leave the phone.
