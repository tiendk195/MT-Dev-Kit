#!/usr/bin/env python3
"""Generate the commit-activity SVG for the README (MT Dev Kit brand: Dark Sunset).

Reads `git log` + `git tag` from the repository this script lives in and writes
assets/readme/commit-activity.svg. Re-run after new commits land:

    python3 scripts/gen-commit-chart.py
"""
import subprocess
import datetime as dt
import html
from collections import Counter
from pathlib import Path

# --- brand (Dark Sunset) -------------------------------------------------
BG = "#120d14"; SURFACE = "#1a121c"; SURFACE2 = "#251a29"; LINE = "#3b2b3f"
INK = "#f4eae6"; MUTED = "#b5a6ae"; ACCENT = "#ff8a5b"; ACCENT2 = "#f27da8"
BLUE = "#38bdf8"; GREEN = "#22c55e"; GOLD = "#e8c26a"
W, H, PAD = 880, 470, 28
FONT = "-apple-system,BlinkMacSystemFont,Segoe UI,Roboto,Helvetica,Arial,sans-serif"
MONO = "ui-monospace,SFMono-Regular,Menlo,Consolas,monospace"

ROOT = Path(__file__).resolve().parent.parent

def sh(*args: str) -> str:
    return subprocess.run(args, capture_output=True, text=True, check=True, cwd=ROOT).stdout

def collect():
    commits = []
    for line in sh("git", "log", "--format=%H|%ad|%an|%s",
                   "--date=format:%Y-%m-%d %H:%M").splitlines():
        h, d, a, s = line.split("|", 3)
        commits.append(dict(hash=h[:7], day=d.split()[0], time=d, author=a, subject=s))
    commits.reverse()
    tags = {}
    for line in sh("git", "tag", "-l", "--format=%(refname:short) %(creatordate:iso8601)").splitlines():
        name, date = line.split(maxsplit=1)
        tags.setdefault(date.split("T")[0], []).append(name)
    return commits, tags

def commit_type(subject: str) -> str:
    prefix = subject.split(":", 1)[0].strip().lower()
    if prefix.startswith(("feat",)):
        return "feat"
    if prefix.startswith(("fix",)):
        return "fix"
    if prefix.startswith(("docs",)):
        return "docs"
    if prefix.startswith(("ci", "chore", "build")):
        return "ci/chore"
    return "other"

TYPE_COLORS = {"feat": ACCENT, "fix": BLUE, "docs": GREEN, "ci/chore": GOLD, "other": MUTED}

def esc(v): return html.escape(str(v), quote=True)

def day_label(day: str) -> str:
    d = dt.date.fromisoformat(day)
    return d.strftime("%b %d")

def build_svg(commits, tags):
    days = sorted({c["day"] for c in commits})
    per_day = Counter(c["day"] for c in commits)
    authors = Counter(c["author"] for c in commits)
    types = Counter(commit_type(c["subject"]) for c in commits)
    today = dt.date.today().strftime("%b %d, %Y")

    parts = []
    parts.append(f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" '
                 f'viewBox="0 0 {W} {H}" role="img" '
                 f'aria-label="MT Dev Kit commit activity: {len(commits)} commits, '
                 f'{sum(len(v) for v in tags.values())} releases, {len(authors)} authors">')
    parts.append(f'<rect width="{W}" height="{H}" rx="14" fill="{BG}"/>')
    parts.append(f'<rect x="0.5" y="0.5" width="{W-1}" height="{H-1}" rx="14" fill="none" stroke="{LINE}"/>')

    # header -------------------------------------------------------------
    tx, ty = PAD, PAD + 8
    parts.append(f'<circle cx="{tx+9}" cy="{ty+2}" r="9" fill="{SURFACE2}" stroke="{ACCENT}" stroke-width="1.2"/>')
    parts.append(f'<text x="{tx+4}" y="{ty+7}" font-family="{MONO}" font-size="11" fill="{ACCENT}">&gt;_</text>')
    parts.append(f'<text x="{tx+28}" y="{ty+8}" font-family="{FONT}" font-weight="600" '
                 f'font-size="17" fill="{INK}">MT Dev Kit · commit activity</text>')
    parts.append(f'<text x="{W-PAD}" y="{ty+8}" text-anchor="end" font-family="{MONO}" '
                 f'font-size="11" fill="{MUTED}">updated {esc(today)}</text>')

    # stat chips ----------------------------------------------------------
    chips = [(f"{len(commits)}", "commits"), (str(sum(len(v) for v in tags.values())), "releases"),
             (str(len(authors)), "authors"), (f"{len(days)}", "active days")]
    cx = PAD
    cy = PAD + 30
    for value, label in chips:
        wtext = 34 + 7 * len(value)
        parts.append(f'<rect x="{cx}" y="{cy}" width="{wtext}" height="26" rx="8" fill="{SURFACE}" stroke="{LINE}"/>')
        parts.append(f'<text x="{cx+12}" y="{cy+17.5}" font-family="{MONO}" font-weight="600" '
                     f'font-size="13" fill="{ACCENT}">{esc(value)}</text>')
        parts.append(f'<text x="{cx+12+7*len(value)+6}" y="{cy+17.5}" font-family="{FONT}" '
                     f'font-size="11.5" fill="{MUTED}">{esc(label)}</text>')
        cx += wtext + 10

    # panel 1: commits per day + version flags ----------------------------
    p1x, p1y, p1w, p1h = PAD, PAD + 70, W - 2 * PAD, 190
    parts.append(f'<rect x="{p1x}" y="{p1y}" width="{p1w}" height="{p1h}" rx="10" fill="{SURFACE}" stroke="{LINE}"/>')
    parts.append(f'<text x="{p1x+18}" y="{p1y+26}" font-family="{FONT}" font-weight="600" '
                 f'font-size="13" fill="{INK}">Commits per day</text>')
    parts.append(f'<text x="{p1x+18}" y="{p1y+42}" font-family="{FONT}" '
                 f'font-size="11" fill="{MUTED}">version tags marked</text>')

    n = len(days)
    inner_x = p1x + 44
    inner_w = p1w - 66
    base_y = p1y + p1h - 46
    max_h = p1h - 118
    max_v = max(per_day.values())
    step = inner_w / n
    bar_w = min(64, step * 0.5)
    for i, day in enumerate(days):
        cxx = inner_x + step * i + step / 2
        v = per_day[day]
        bh = max(6, max_h * v / max_v)
        parts.append(f'<rect x="{cxx-bar_w/2}" y="{base_y-bh}" width="{bar_w}" height="{bh}" rx="5" fill="{ACCENT}" opacity="0.92"/>')
        parts.append(f'<text x="{cxx}" y="{base_y-bh-8}" text-anchor="middle" font-family="{MONO}" '
                     f'font-weight="600" font-size="13" fill="{INK}">{v}</text>')
        parts.append(f'<text x="{cxx}" y="{base_y+16}" text-anchor="middle" font-family="{MONO}" '
                     f'font-size="10.5" fill="{MUTED}">{esc(day_label(day))}</text>')
        flags = tags.get(day, [])
        fy = p1y + 58
        for name in flags:
            fw = 15 + 6.6 * len(name)
            fx = cxx - fw / 2
            parts.append(f'<rect x="{fx}" y="{fy}" width="{fw}" height="17" rx="8.5" fill="{SURFACE2}" stroke="{ACCENT}" stroke-width="1"/>')
            parts.append(f'<text x="{cxx}" y="{fy+12.3}" text-anchor="middle" font-family="{MONO}" '
                         f'font-size="9.5" fill="{ACCENT}">{esc(name)}</text>')
            fy += 21
    parts.append(f'<line x1="{inner_x-14}" y1="{base_y}" x2="{p1x+p1w-22}" y2="{base_y}" stroke="{LINE}"/>')

    # panel 2: authors ------------------------------------------------------
    p2y, p2h = PAD + 276, H - PAD - (PAD + 276)
    half = (W - 2 * PAD - 14) / 2
    parts.append(f'<rect x="{PAD}" y="{p2y}" width="{half}" height="{p2h}" rx="10" fill="{SURFACE}" stroke="{LINE}"/>')
    parts.append(f'<text x="{PAD+18}" y="{p2y+26}" font-family="{FONT}" font-weight="600" '
                 f'font-size="13" fill="{INK}">By author</text>')
    ax = PAD + 18
    ay = p2y + 48
    colors = [ACCENT, ACCENT2, BLUE]
    max_a = max(authors.values())
    for i, (name, cnt) in enumerate(authors.most_common()):
        bw = (half - 96) * cnt / max_a
        parts.append(f'<text x="{ax}" y="{ay+i*24+4}" font-family="{FONT}" font-size="11.5" fill="{MUTED}">{esc(name)}</text>')
        parts.append(f'<rect x="{ax+92}" y="{ay+i*24-9}" width="{max(bw,4)}" height="13" rx="4" fill="{colors[i%3]}" opacity="0.9"/>')
        parts.append(f'<text x="{ax+92+max(bw,4)+8}" y="{ay+i*24+3}" font-family="{MONO}" font-size="11" fill="{INK}">{cnt}</text>')

    # panel 3: commit types -------------------------------------------------
    p3x = PAD + half + 14
    parts.append(f'<rect x="{p3x}" y="{p2y}" width="{half}" height="{p2h}" rx="10" fill="{SURFACE}" stroke="{LINE}"/>')
    parts.append(f'<text x="{p3x+18}" y="{p2y+26}" font-family="{FONT}" font-weight="600" '
                 f'font-size="13" fill="{INK}">By type</text>')
    max_t = max(types.values())
    for i, (tname, cnt) in enumerate(types.most_common()):
        bw = (half - 130) * cnt / max_t
        parts.append(f'<text x="{p3x+18}" y="{ay+i*24+4}" font-family="{MONO}" font-size="11.5" fill="{MUTED}">{esc(tname)}</text>')
        parts.append(f'<rect x="{p3x+110}" y="{ay+i*24-9}" width="{max(bw,4)}" height="13" rx="4" fill="{TYPE_COLORS.get(tname, MUTED)}" opacity="0.9"/>')
        parts.append(f'<text x="{p3x+110+max(bw,4)+8}" y="{ay+i*24+3}" font-family="{MONO}" font-size="11" fill="{INK}">{cnt}</text>')

    parts.append("</svg>")
    return "\n".join(parts)

def main():
    commits, tags = collect()
    svg = build_svg(commits, tags)
    out = ROOT / "assets" / "readme" / "commit-activity.svg"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(svg)
    print(f"wrote {out} ({len(svg)} bytes, {len(commits)} commits, {sum(len(v) for v in tags.values())} tags)")

if __name__ == "__main__":
    main()
