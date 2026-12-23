# Public release export

The private repository keeps the full history and internal files. The public repository is a separate folder made by
`export-public.sh`:

```bash
bash tools/release/export-public.sh ../zker-hub-link-public --name "Your Name" --email "you@users.noreply.github.com" [--message "0.20.78"]
```

- Takes `git archive` of `HEAD`, so the work tree must be clean. Paths marked `export-ignore` in `.gitattributes`
  (`.claude/`, `memory/`, `research_notes/`, `handoff/`, `dashboard/`, `.agents/`, `CLAUDE.md`,
  `notes/`, and `reports/` except `reports/images/`) are left out.
- The first run creates a git repository in the destination with one commit and a marker file `.zker-public-export`.
  Later runs replace everything except `.git` and add one commit each (nothing is committed when nothing changed).
- Destination guard: the destination is resolved with `realpath`. The run refuses when it is the source repository, inside
  it, or contains it; when it is non-empty and has no `.zker-public-export` and `.git` from a previous run; or when it has
  uncommitted changes. Nothing is deleted in a refused run.
- Before the destination is touched, every exported file (binaries included) is scanned, case-insensitively. Markers are
  derived at run time from the private repository's history and never written in any file:
  - `email`: every author and committer address in `git log --all`, and each address's local part (4+ characters), except the
    handle in a GitHub noreply `--email`, which is public anyway;
  - `name`: every author or committer name of two or more words;
  - `host`: every host (and its first label) that any `charge_share_url.txt`, at any path, ever held, except `*.github.io`.
  The `--name` and `--email` given on the command line are allowed (so is `noreply@anthropic.com`). A hit prints only the
  file path and the category, never the marker. The script and its tests are scanned like any other file.
  The run also stops on `keys.properties`, `*.keystore`, `*.jks`, `*.p12`, `*.apk` or `*.jsonl` files. If `gitleaks` is
  installed it runs `gitleaks detect --no-git` too; otherwise it prints `gitleaks not installed — SKIPPED`.
- It never pushes. Push the destination yourself when you have checked it.
- The exported tree builds on its own: `bash app/build.sh` (needs a signing key, see the top-level README) and
  `node --test tools/**/*.test.mjs`.

## Publishing

`publish.sh` is run by the owner only. It checks the build, exports, pushes `main` and creates the GitHub Release of the
current version with its APK. It stops if the destination is on a branch other than `main`.

```bash
bash tools/release/publish.sh [--dest <folder>] [--no-release] [--test] [--dry-run]
```

`--test` publishes the current build as a GitHub pre-release, never "Latest":

- The same checks run. The destination must already be a previous export, clean and on `main`, so a stable release comes
  first. It cannot be combined with `--no-release`.
- The source is exported to branch `beta` and pushed there; `main` is untouched. The destination is switched back to `main`
  however the run ends; files left by an unfinished export are kept.
- The uploaded APK name ends `-test.apk` and the notes start "Test build, not for everyday use".
- A pre-release is still public: anyone can see and download it.
- It uses up its version number: the next stable release takes a higher one.

