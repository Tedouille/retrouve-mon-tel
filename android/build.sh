#!/bin/bash
# Compile l'APK sans Gradle ni Android Studio.
# Paquets Ubuntu/Debian : aapt dalvik-exchange zipalign apksigner openjdk-17-jdk (ou plus récent)
# Signature : définir SONNERIE_KS (chemin du .jks) et SONNERIE_KS_PASS.
# Sans clé, une clé jetable est créée : l'APK ne pourra pas s'installer par-dessus la version publiée.
set -euo pipefail
cd "$(dirname "$0")"

ANDROID_JAR_URL="https://repo1.maven.org/maven2/org/robolectric/android-all/14-robolectric-10818077/android-all-14-robolectric-10818077.jar"
[ -f android.jar ] || curl -fL -o android.jar "$ANDROID_JAR_URL"   # API 34, ~130 Mo

rm -rf out && mkdir -p out/classes
aapt2 compile --dir res -o out/res.zip
aapt2 link out/res.zip -o out/base.apk --manifest AndroidManifest.xml -I android.jar \
  --min-sdk-version 26 --target-sdk-version 34
javac --release 8 -encoding UTF-8 -classpath android.jar -d out/classes $(find src -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/classes
cp out/base.apk out/unaligned.apk
(cd out && zip -q -j unaligned.apk classes.dex)
zipalign -f -p 4 out/unaligned.apk out/aligned.apk

KS="${SONNERIE_KS:-}"
PASS="${SONNERIE_KS_PASS:-}"
if [ -z "$KS" ]; then
  echo "SONNERIE_KS non défini : signature avec une clé jetable (out/debug.jks)." >&2
  KS=out/debug.jks; PASS=debugpass
  keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias sonnerie \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Retrouve mon tel (debug)" 2>/dev/null
fi
apksigner sign --ks "$KS" --ks-pass "pass:$PASS" --ks-key-alias sonnerie --out out/RetrouveMonTel.apk out/aligned.apk
apksigner verify out/RetrouveMonTel.apk && echo "OK : android/out/RetrouveMonTel.apk"
