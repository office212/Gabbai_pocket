#!/usr/bin/env python3
"""Builds the bundled offline place list and world map.

Inputs (download into one directory, pass it as argv[1]):
  https://download.geonames.org/export/dump/cities5000.zip   -> x_cities5000/cities5000.txt
  https://download.geonames.org/export/dump/IL.zip           -> x_IL/IL.txt
  https://download.geonames.org/export/dump/admin1CodesASCII.txt
  Natural Earth ne_50m_land.geojson / ne_50m_lakes.geojson   -> land.geojson / lakes.geojson
Outputs: app/src/main/assets/{places.bin,world.bin} (argv[2]); both are gzip streams.
GeoNames data is CC BY 4.0; Natural Earth is public domain.
"""
import csv, gzip, json, re, struct, sys
from pathlib import Path

src, out = Path(sys.argv[1]), Path(sys.argv[2])
HEB = re.compile(r"^[\u05d0-\u05ea][\u05d0-\u05ea\u05f3\u05f4'\" \-–־]+$")
admin = {l.split("\t")[0]: l.split("\t")[1] for l in (src / "admin1CodesASCII.txt").read_text("utf8").splitlines()}

# Hebrew names tagged as such, best first: preferred, then not colloquial/historic.
#   unzip -p alternateNamesV2.zip alternateNamesV2.txt | awk -F'\\t' '$3=="he"' > he_names.txt
hebrew = {}
for l in (src / "he_names.txt").read_text("utf8").splitlines():
    c = (l.split("\t") + [""] * 8)[:8]
    if not HEB.match(c[3]): continue
    rank = (c[4] != "1", c[6] == "1" or c[7] == "1", c[5] == "1", int(c[0]))
    if c[1] not in hebrew or rank < hebrew[c[1]][0]: hebrew[c[1]] = (rank, c[3])

rows = {}
def load(path, keep):
    with open(path, encoding="utf8") as f:
        for r in csv.reader(f, delimiter="\t", quoting=csv.QUOTE_NONE):
            if r[6] != "P" or r[7] in ("PPLX", "PPLH", "PPLQ", "PPLW") or not keep(r):
                continue
            rows[r[0]] = r
load(src / "x_cities5000/cities5000.txt", lambda r: True)
# Israel in full: every inhabited place with a Hebrew name, so small yishuvim are searchable.
load(src / "x_IL/IL.txt", lambda r: int(r[14] or 0) > 0 or any(HEB.match(a) for a in r[3].split(",")))

lines = []
for r in sorted(rows.values(), key=lambda r: -int(r[14] or 0)):
    he = hebrew[r[0]][1] if r[0] in hebrew else ""
    if not he: he = next((a.strip() for a in r[3].split(",") if HEB.match(a.strip())), "")
    name = re.sub("[‘’ʻ`]", "'", r[1])
    ascii_ = r[2] if r[2] != name else ""
    region, country = admin.get(f"{r[8]}.{r[10]}", ""), r[8]
    if r[17] == "Asia/Jerusalem": region, country = "", "IL" if country == "IL" else ""
    elev = r[15] if r[15] else r[16]
    elev = max(0, int(elev)) if elev and int(elev) > -1000 else 0
    if not r[17]:
        continue
    lines.append("\t".join([name, ascii_, he, region, country, r[17], f"{float(r[4]):.3f}", f"{float(r[5]):.3f}", str(elev)]))
data = ("\n".join(lines) + "\n").encode("utf8")
(out / "places.bin").write_bytes(gzip.compress(data, 9, mtime=0))
print(len(lines), "places", len(data), "->", (out / "places.bin").stat().st_size)

def simplify(p, eps):
    keep = [False] * len(p); keep[0] = keep[-1] = True; st = [(0, len(p) - 1)]
    while st:
        a, b = st.pop()
        (x1, y1), (x2, y2) = p[a], p[b]; dx, dy = x2 - x1, y2 - y1; L = (dx * dx + dy * dy) ** .5
        best, k = eps, -1
        for i in range(a + 1, b):
            x, y = p[i]
            d = abs(dy * (x - x1) - dx * (y - y1)) / L if L else ((x - x1) ** 2 + (y - y1) ** 2) ** .5
            if d > best: best, k = d, i
        if k >= 0: keep[k] = True; st += [(a, k), (k, b)]
    return [q for q, f in zip(p, keep) if f]

buf, n, pts = bytearray(), 0, 0
for kind, name, mn in ((0, "land", .1), (1, "lakes", .4)):
    for ft in json.loads((src / f"{name}.geojson").read_text())["features"]:
        g = ft["geometry"]; polys = [g["coordinates"]] if g["type"] == "Polygon" else g["coordinates"]
        for poly in polys:
            ring = [(x, max(-85, y)) for x, y, *_ in poly[0]]
            xs, ys = [q[0] for q in ring], [q[1] for q in ring]
            if max(max(xs) - min(xs), max(ys) - min(ys)) < mn: continue
            r = simplify(ring, .025)
            if len(r) < 4: continue
            buf += struct.pack(">BH", kind, len(r)); n += 1; pts += len(r)
            for x, y in r: buf += struct.pack(">hh", round(x * 180), round(y * 180))
blob = struct.pack(">H", n) + bytes(buf)
(out / "world.bin").write_bytes(gzip.compress(blob, 9, mtime=0))
print(n, "rings", pts, "points ->", (out / "world.bin").stat().st_size)
