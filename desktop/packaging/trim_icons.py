# Keeps only the icon classes the app uses in material-icons-extended (saves ~35 MB).
import re, sys, zipfile, pathlib, shutil
src, jar = sys.argv[1], sys.argv[2]
used = set()
for f in pathlib.Path(src).rglob("*.kt"):
    for style, name in re.findall(r"Icons\.(Rounded|Default|Filled|Outlined|AutoMirrored\.Rounded)\.([A-Za-z0-9_]+)", f.read_text(encoding="utf-8")):
        used.add(name)
tmp = jar + ".tmp"
kept = dropped = 0
with zipfile.ZipFile(jar) as zin, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
    for e in zin.infolist():
        m = re.match(r"androidx/compose/material/icons/(?:automirrored/)?[a-z]+/([A-Za-z0-9_]+?)Kt(\$.*)?\.class$", e.filename)
        if m and m.group(1) not in used:
            dropped += 1; continue
        kept += 1; zout.writestr(e, zin.read(e.filename))
shutil.move(tmp, jar)
print(f"icons: {len(used)} used, kept {kept} entries, dropped {dropped}")
