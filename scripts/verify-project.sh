#!/usr/bin/env bash
# Static project verification. No Android SDK needed.
set -u
cd "$(dirname "$0")/.."
fail=0
need(){ [ -e "$1" ] && echo "  ok  $1" || { echo "  MISSING  $1"; fail=1; }; }
echo "== Required files =="
for f in settings.gradle.kts build.gradle.kts gradle.properties gradlew app/build.gradle.kts engine/build.gradle.kts \
  app/src/main/AndroidManifest.xml .github/workflows/android.yml README.md TERMUX_GUIDE.md \
  app/src/main/kotlin/com/monova/launcher/launcher/LauncherActivity.kt app/src/main/kotlin/com/monova/launcher/data/Db.kt \
  engine/src/main/kotlin/com/monova/engine/ThemeValidator.kt; do need "$f"; done
echo "== Manifest HOME filter =="
grep -q 'android.intent.category.HOME' app/src/main/AndroidManifest.xml && echo "  ok  HOME category" || { echo "  MISSING HOME category"; fail=1; }
echo "== Theme assets =="
n=$(ls app/src/main/assets/themes/*.json 2>/dev/null | grep -v index.json | wc -l); echo "  $n theme files"; [ "$n" -ge 15 ] || fail=1
if command -v python3 >/dev/null; then
python3 - <<'PY' || fail=1
import json,glob,re,sys
hx=re.compile(r'^#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})$'); bad=0; ids=set()
for f in glob.glob('app/src/main/assets/themes/*.json'):
    if f.endswith('index.json'): continue
    try: d=json.load(open(f))
    except Exception as e: print("  BAD JSON",f,e); bad=1; continue
    if d['id'] in ids: print("  DUP id",d['id']); bad=1
    ids.add(d['id'])
    if not all(hx.match(v) for v in d['palette'].values()): print("  BAD color",f); bad=1
print("  theme JSON ok" if not bad else "  theme JSON PROBLEMS"); sys.exit(bad)
PY
python3 -c "import xml.dom.minidom,glob,sys
for f in glob.glob('app/src/main/**/*.xml',recursive=True): xml.dom.minidom.parse(f)
print('  XML well-formed')" || fail=1
else echo "  (python3 missing: skipped JSON/XML checks -> pkg install python)"; fi
echo "== Kotlin sources =="; echo "  $(find . -name '*.kt' | wc -l) files, $(cat $(find . -name '*.kt') | wc -l) lines"
[ "$fail" = 0 ] && { echo "VERIFY: PASSED (static checks only; this does not compile the code)"; exit 0; } || { echo "VERIFY: FAILED"; exit 1; }
