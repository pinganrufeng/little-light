#!/bin/bash
set -euo pipefail
B=/opt/android/bt/android-15; JAR=/opt/android/pf/android-35/android.jar
cd /home/claude/apk
python3 - <<'PY'
import re
s=open('/home/claude/littlelight/index.html').read()
s=re.sub(r'<link (rel="preconnect"|href="https://fonts)[^>]*>\n','',s)
s=s.replace('<link rel="artifact-thumbnail" href="thumb.jpg">\n','')
s=s.replace('    <claude-share></claude-share>\n','').replace('claude-share{--claude-radius:999px}\n','')
s=s.replace('font:16px/1.5 Sora,"Noto Sans SC",system-ui','font:16px/1.5 "PingFang SC","OPlusSans 3.0","HarmonyOS Sans SC","MiSans","Noto Sans SC",system-ui')
import re as _re
s=_re.sub(r'light-dark\(([^,()]+(?:\([^()]*\))?),[^()]+(?:\([^()]*\))?\)',lambda m:m.group(1),s)
for a,b in [('color-mix(in srgb,var(--bg) 82%,transparent)','rgba(245,241,255,.85)'),('color-mix(in srgb,var(--card) 88%,transparent)','rgba(255,255,255,.9)'),
 ('color-mix(in srgb,var(--glow) 40%,transparent)','rgba(255,217,138,.4)'),('color-mix(in srgb,var(--v) 10%,var(--card))','#f2ebfe')]:
    assert a in s,a; s=s.replace(a,b)
s=s.replace(':root{color-scheme:light dark;',':root{color-scheme:light;')
assert 'light-dark(' not in s and 'color-mix(' not in s
assert 'googleapis' not in s and 'claude-share' not in s
open('assets/index.html','w').write(s)
PY
rm -rf build && mkdir -p build/gen build/classes build/dex
$B/aapt2 compile --dir res -o build/res.zip
$B/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip \
  --min-sdk-version 26 --target-sdk-version 34 --version-code ${VC:-1} --version-name ${VN:-1.0} --auto-add-overlay
javac -source 8 -target 8 -bootclasspath $JAR:$B/core-lambda-stubs.jar -encoding UTF-8 -Xlint:-options -d build/classes \
  $(find build/gen src -name '*.java')
$B/d8 --release --min-api 26 --lib $JAR --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -X ../unsigned.apk classes.dex)
$B/zipalign -P 16 -f 4 build/unsigned.apk build/aligned.apk
if [ ! -f xiaoming.jks ]; then
  keytool -genkeypair -keystore xiaoming.jks -alias xiaoming -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KSPASS" -keypass "$KSPASS" -dname "CN=Little Light, O=Little Light, C=NG" 2>/dev/null
fi
$B/apksigner sign --ks xiaoming.jks --ks-key-alias xiaoming --ks-pass env:KSPASS --key-pass env:KSPASS --out build/xiaoming.apk build/aligned.apk
$B/apksigner verify --verbose build/xiaoming.apk | head -6
ls -la build/xiaoming.apk
