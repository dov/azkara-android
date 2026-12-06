#!/usr/bin/env python3
"""Sets up an app on Google Play from the command line.

    tools/setup_app.py <play-console-app-url> [options]

The URL is the app's page in the Play Console (the app must already have been
created there; the API cannot create apps or change free/paid). From it the
script takes the developer and app ids (used for console deep links).

By default it sets up a FREE app WITHOUT internet access:
  * verifies the release bundle does not request android.permission.INTERNET
    (use --allow-internet to skip that check),
  * builds the bundle with tools/build.sh (--no-build to reuse the existing one),
  * stages in ONE Play "edit": the .aab, app details, the store listing texts
    and graphics for every language found under play/, and the release on the
    chosen track (default: internal testing),
  * prints a summary plus the Console-only declarations (content rating, data
    safety, ...) with the answers for an offline free app,
  * asks for confirmation, and only then commits the edit. Nothing is visible
    on Google Play before that; without confirmation the edit is discarded.

Required inputs (the script exits naming whatever is missing):
  * service account JSON: PLAY_SERVICE_ACCOUNT_JSON in the environment or .env,
    or --service-account. The account must be invited in the Console under
    Users and permissions, with release/store listing rights.
  * play/app.json:
        {"defaultLanguage": "he-IL", "contactEmail": "...",
         "contactWebsite": "https://...",          (optional)
         "privacyPolicyUrl": "https://...",        (Console-only, in checklist)
         "category": "Books & Reference"}          (Console-only, in checklist)
  * for every language dir play/<locale>/ (e.g. play/he-IL/):
        title.txt (<=30 chars), short.txt (<=80), full.txt (<=4000),
        icon.png (512x512), feature.png (1024x500),
        screenshots/*.png|jpg (2..8 phone screenshots),
        release_notes.txt (optional, <=500)

Tracks: internal (default), alpha (the default Closed testing track), beta (Open
testing), production, or the name of a custom closed track you created in the Console
(--track "my-track"). For a closed or internal track, --testers-group GROUP@googlegroups.com
sets that Google Group as the tester list (it replaces the track's current groups);
individual tester emails and the countries of a closed track are Console-only (the
printed checklist lists them).

Use --dry-run to stage and validate the edit on Play and then discard it.
"""
import argparse
import json
import mimetypes
import os
import re
import struct
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLAY_DIR = ROOT / "play"
API = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications"
UPLOAD = "https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications"
SCOPE = "https://www.googleapis.com/auth/androidpublisher"
AAB = ROOT / "app/build/outputs/bundle/release/Azkara-release.aab"
TRACK_RE = re.compile(r"^[A-Za-z0-9][A-Za-z0-9 _.-]{0,63}$")
STD_TRACKS = {"internal": "Internal testing", "alpha": "Closed testing (default track)",
              "beta": "Open testing", "production": "Production"}
LOCALE_RE = re.compile(r"^[a-z]{2,3}(-[A-Za-z0-9]{2,8})*$")

URL_RE = re.compile(r"play\.google\.com/console/(?:u/\d+/)?developers/(\d+)/app/(\d+)")


class Missing(Exception):
    pass


def fail(msg):
    print(f"setup_app: {msg}", file=sys.stderr)
    sys.exit(1)


def load_dotenv():
    env = ROOT / ".env"
    if env.exists():
        for line in env.read_text().splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                k, v = line.split("=", 1)
                os.environ.setdefault(k.strip(), v.strip())


# ---------------------------------------------------------------- inputs

def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return struct.unpack(">II", head[16:24])


def read_text(path, maxlen, problems, required=True):
    if not path.exists():
        if required:
            problems.append(f"missing {path.relative_to(ROOT)}")
        return None
    text = path.read_text(encoding="utf-8").strip()
    if required and not text:
        problems.append(f"{path.relative_to(ROOT)} is empty")
    if len(text) > maxlen:
        problems.append(f"{path.relative_to(ROOT)}: {len(text)} chars, max {maxlen}")
    return text


def check_image(path, problems, exact=None, minmax=None):
    rel = path.relative_to(ROOT)
    if not path.exists():
        problems.append(f"missing {rel}")
        return
    size = png_size(path)
    if path.suffix.lower() == ".png" and size:
        if exact and size != exact:
            problems.append(f"{rel}: is {size[0]}x{size[1]}, must be {exact[0]}x{exact[1]}")
        if minmax and not all(minmax[0] <= s <= minmax[1] for s in size):
            problems.append(f"{rel}: is {size[0]}x{size[1]}, each side must be {minmax[0]}-{minmax[1]}")
    elif exact:
        problems.append(f"{rel}: must be a PNG")


def load_listings(problems):
    """Returns {locale: {title, short, full, notes, icon, feature, shots}}."""
    listings = {}
    if not PLAY_DIR.is_dir():
        problems.append("missing play/ directory (store listing content)")
        return listings
    for d in sorted(p for p in PLAY_DIR.iterdir() if p.is_dir() and LOCALE_RE.match(p.name)):
        L = {}
        L["title"] = read_text(d / "title.txt", 30, problems)
        L["short"] = read_text(d / "short.txt", 80, problems)
        L["full"] = read_text(d / "full.txt", 4000, problems)
        L["notes"] = read_text(d / "release_notes.txt", 500, problems, required=False) or "Initial release"
        L["icon"] = d / "icon.png"
        L["feature"] = d / "feature.png"
        check_image(L["icon"], problems, exact=(512, 512))
        check_image(L["feature"], problems, exact=(1024, 500))
        shots = sorted(p for p in (d / "screenshots").glob("*") if p.suffix.lower() in (".png", ".jpg", ".jpeg")) \
            if (d / "screenshots").is_dir() else []
        if not 2 <= len(shots) <= 8:
            problems.append(f"play/{d.name}/screenshots/: {len(shots)} images, need 2-8 phone screenshots")
        for s in shots:
            check_image(s, problems, minmax=(320, 3840))
        L["shots"] = shots
        listings[d.name] = L
    if not listings:
        problems.append("no language directory under play/ (e.g. play/he-IL/)")
    return listings


def load_app_json(problems):
    path = PLAY_DIR / "app.json"
    if not path.exists():
        problems.append("missing play/app.json (defaultLanguage, contactEmail, privacyPolicyUrl, category)")
        return {}
    cfg = json.loads(path.read_text(encoding="utf-8"))
    for key in ("defaultLanguage", "contactEmail", "privacyPolicyUrl", "category"):
        if not cfg.get(key):
            problems.append(f"play/app.json: missing '{key}'")
    return cfg


def gradle_application_id():
    m = re.search(r'applicationId\s*=\s*"([^"]+)"', (ROOT / "app/build.gradle.kts").read_text())
    return m.group(1) if m else None


def bundle_requests_internet(aab):
    import zipfile
    with zipfile.ZipFile(aab) as z:
        manifest = z.read("base/manifest/AndroidManifest.xml")
    return b"android.permission.INTERNET" in manifest


# ---------------------------------------------------------------- Play API

class Play:
    def __init__(self, sa_path, package):
        from google.oauth2 import service_account
        from google.auth.transport.requests import AuthorizedSession
        creds = service_account.Credentials.from_service_account_file(sa_path, scopes=[SCOPE])
        self.s = AuthorizedSession(creds)
        self.pkg = package
        self.edit = None

    def _check(self, r, what):
        if not r.ok:
            try:
                msg = r.json()["error"]["message"]
            except Exception:
                msg = r.text[:300]
            fail(f"{what} failed ({r.status_code}): {msg}")
        return r.json() if r.content else {}

    def call(self, method, path, what, **kw):
        return self._check(self.s.request(method, f"{API}/{self.pkg}/{path}", **kw), what)

    def open_edit(self):
        self.edit = self.call("POST", "edits", "opening edit (is the service account invited "
                              "in the Console, and does the package exist?)", json={})["id"]

    def upload(self, path, content_type, file, what):
        with open(file, "rb") as f:
            r = self.s.post(f"{UPLOAD}/{self.pkg}/{path}", params={"uploadType": "media"},
                            data=f, headers={"Content-Type": content_type}, timeout=900)
        return self._check(r, what)

    def e(self, path):
        return f"edits/{self.edit}/{path}"


def stage(play, cfg, listings, track, status, aab, testers_group=None):
    print("Uploading bundle ...")
    bundle = play.upload(play.e("bundles"), "application/octet-stream", aab, "bundle upload")
    code = bundle["versionCode"]
    print(f"  versionCode {code}")

    play.call("PUT", play.e("details"), "app details", json={
        "defaultLanguage": cfg["defaultLanguage"],
        "contactEmail": cfg["contactEmail"],
        **({"contactWebsite": cfg["contactWebsite"]} if cfg.get("contactWebsite") else {}),
    })

    for loc, L in listings.items():
        print(f"Listing {loc} ...")
        play.call("PUT", play.e(f"listings/{loc}"), f"listing {loc}", json={
            "language": loc, "title": L["title"], "shortDescription": L["short"], "fullDescription": L["full"]})
        for typ, files in (("icon", [L["icon"]]), ("featureGraphic", [L["feature"]]),
                           ("phoneScreenshots", L["shots"])):
            play.call("DELETE", play.e(f"listings/{loc}/{typ}"), f"clearing {typ}")
            for f in files:
                ctype = mimetypes.guess_type(f.name)[0] or "image/png"
                play.upload(play.e(f"listings/{loc}/{typ}"), ctype, f, f"uploading {f.name}")

    play.call("PUT", play.e(f"tracks/{track}"), f"release on track {track}", json={
        "track": track,
        "releases": [{
            "versionCodes": [str(code)], "status": status,
            "releaseNotes": [{"language": loc, "text": L["notes"]} for loc, L in listings.items()],
        }]})
    if testers_group:
        play.call("PUT", play.e(f"testers/{track}"), f"testers group for track {track}",
                  json={"googleGroups": [testers_group]})
    play.call("POST", play.e(":validate"), "validating edit")
    return code


# ---------------------------------------------------------------- main

def checklist(cfg, dev, app, internet, track="internal", testers_group=None):
    base = f"https://play.google.com/console/u/0/developers/{dev}/app/{app}"
    net = "uses the internet" if internet else "has no internet access / collects nothing"
    testing = ""
    if track != "production":
        grp = f"set through the API: {testers_group}" if testers_group else "NOT set by this run"
        testing = f"""
  Testing > {STD_TRACKS.get(track, 'Closed testing')} (track '{track}')   {base}/tracks
    - Testers (Google Group) ........... {grp}
    - Testers (individual emails) ...... Console only: create/choose an email list and tick it
    - Countries / regions .............. Console only: choose at least one for the track
    - Opt-in link ...................... copy it from the Testers tab and send it to the testers
    - Personal developer accounts ...... closed testing may require 12+ opted-in testers for 14 days before
                                         production access (check the current rule in the Console)"""
    return f"""\
Console-only declarations (the API cannot set these) -- answers for an app that {net}:
  Play Console > App content            {base}/app-content/overview
    - Privacy policy URL ............... {cfg['privacyPolicyUrl']}
    - App access ....................... all functionality available without special access
    - Ads .............................. No, the app contains no ads
    - Content rating questionnaire ..... category utility/reference; answer No to everything
    - Target audience .................. choose age groups (not exclusively children => no Families policy)
    - Data safety ...................... {'collects/shares no user data' if not internet else 'fill in according to the app'}
    - News app / Government / Financial / Health ... No
  Main store listing > Category ........ {cfg['category']}   {base}/main-store-listing
  Pricing .............................. app must be FREE (chosen when the app was created; cannot be changed to paid later,
                                         check under Monetize > Products > App pricing)""" + testing


def main():
    ap = argparse.ArgumentParser(description="Set up a Google Play app (free, offline by default).",
                                 epilog=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("url", help="Play Console app URL")
    ap.add_argument("--package", help="application id (default: applicationId in app/build.gradle.kts)")
    ap.add_argument("--service-account", help="service account JSON (default: $PLAY_SERVICE_ACCOUNT_JSON)")
    ap.add_argument("--track", default="internal",
                    help="internal (default), alpha (closed testing), beta, production, or a custom closed track name")
    ap.add_argument("--testers-group", metavar="GROUP",
                    help="Google Group email to use as the tester list of the track (not for production)")
    ap.add_argument("--draft", action="store_true",
                    help="stage the release as draft (needed for a never-published app whose Console setup is incomplete)")
    ap.add_argument("--allow-internet", action="store_true",
                    help="the app may request android.permission.INTERNET (default: refuse)")
    ap.add_argument("--aab", type=Path, default=AAB, help=f"bundle to upload (default {AAB.relative_to(ROOT)})")
    ap.add_argument("--no-build", action="store_true", help="do not run tools/build.sh first")
    ap.add_argument("--dry-run", action="store_true", help="stage and validate on Play, then discard; never commits")
    ap.add_argument("--yes", action="store_true", help="skip the confirmation prompt (non-interactive use)")
    args = ap.parse_args()
    load_dotenv()

    problems = []
    m = URL_RE.search(args.url)
    if not m:
        problems.append("URL is not a Play Console app URL (.../developers/<id>/app/<id>/...)")
        dev = app = None
    else:
        dev, app = m.groups()
    package = args.package or gradle_application_id()
    if not package:
        problems.append("cannot determine the package name; pass --package")
    sa = args.service_account or os.environ.get("PLAY_SERVICE_ACCOUNT_JSON")
    if not sa:
        problems.append("no service account: set PLAY_SERVICE_ACCOUNT_JSON (env or .env) or pass --service-account")
    elif not Path(sa).is_file():
        problems.append(f"service account file {sa} not found")
    cfg = load_app_json(problems)
    listings = load_listings(problems)
    if cfg.get("defaultLanguage") and listings and cfg["defaultLanguage"] not in listings:
        problems.append(f"defaultLanguage {cfg['defaultLanguage']} has no play/{cfg['defaultLanguage']}/ directory")
    if not TRACK_RE.match(args.track):
        problems.append(f"invalid track name {args.track!r}")
    if args.testers_group:
        if args.track == "production":
            problems.append("--testers-group does not apply to the production track")
        if not re.match(r"^[^@\s]+@[^@\s]+\.[^@\s]+$", args.testers_group):
            problems.append(f"--testers-group {args.testers_group!r} is not an email address")
    if problems:
        print("setup_app: cannot continue, missing or invalid:", file=sys.stderr)
        for p in problems:
            print(f"  - {p}", file=sys.stderr)
        sys.exit(2)

    if not args.no_build:
        print("Building (tools/build.sh) ...")
        if subprocess.call([str(ROOT / "tools/build.sh")], cwd=ROOT) != 0:
            fail("build failed")
    if not args.aab.is_file():
        fail(f"bundle {args.aab} not found (run tools/build.sh or drop --no-build)")
    internet = bundle_requests_internet(args.aab)
    if internet and not args.allow_internet:
        fail("the bundle requests android.permission.INTERNET, but this setup is for an offline app. "
             "Remove the permission or pass --allow-internet.")

    play = Play(sa, package)
    play.open_edit()
    try:
        status = "draft" if args.draft else "completed"
        code = stage(play, cfg, listings, args.track, status, args.aab, args.testers_group)
        print(f"""
=== Ready to publish (staged, not yet committed) ===
  package ........ {package}
  versionCode .... {code}   ({args.aab.name}, internet permission: {'yes' if internet else 'no'})
  track .......... {args.track} -- {STD_TRACKS.get(args.track, 'custom track')} (release status: {status})
  testers group .. {args.testers_group or '-'}
  languages ...... {', '.join(listings)} (default {cfg['defaultLanguage']})
  contact ........ {cfg['contactEmail']}
""")
        print(checklist(cfg, dev, app, internet, args.track, args.testers_group))
        if args.dry_run:
            print("\n--dry-run: edit validated; discarding it.")
            return
        if not args.yes:
            if not sys.stdin.isatty():
                fail("not interactive; pass --yes to commit without confirmation")
            ans = input(f"\nCommit this to Google Play ({args.track})? Type 'yes' to confirm: ")
            if ans.strip().lower() != "yes":
                print("Aborted; edit discarded, nothing was published.")
                return
        play.call("POST", play.e(":commit"), "commit (if it complains the app is incomplete, "
                  "finish the Console declarations above or rerun with --draft)")
        play.edit = None
        print(f"Committed. Release sent to the {args.track} track.")
    finally:
        if play.edit:  # not committed: discard the staged edit
            try:
                play.s.delete(f"{API}/{package}/edits/{play.edit}")
            except Exception:
                pass


if __name__ == "__main__":
    main()
