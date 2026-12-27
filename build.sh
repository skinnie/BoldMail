#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
DISK="$(realpath "$HERE/../..")"
JDK="${JDK:-$DISK/dev-toolchain/jdk8u504-b01/bin}"
SDK="${SDK:-$DISK/gmaps-bb/mgmaps142/sdk/bb5}"
API="$SDK/lib/net_rim_api.jar"
PG="${PG:-$DISK/dev-toolchain/proguard/proguard-base-6.2.2.jar}"

LIB="${LIB:-$HERE/vendor/BoldHTTPS}"
SOCKET="${SOCKET:-$HERE/vendor/SocketTLS}"
rm -rf "$HERE/build" "$HERE/out" && mkdir -p "$HERE/build" "$HERE/out"

VERSION=$(sed -n 's/^    private static final String VERSION="\([^"]*\)";/\1/p' "$HERE/src/BoldMail.java")
test -n "$VERSION"
sed "s/BoldHTTPS1/BoldMailSeed1/g;s/boldhttps.bin/boldmail.bin/g" "$LIB/src/boldhttps/SessionRandom.java" > "$HERE/out/SessionRandom.java"
# Modern CertificateRequest lists include signature schemes whose first
# octet is not a standalone hash ID. Only track implemented hashes for
# optional client signatures. Keep this compatibility change local to mail.
utils="$SOCKET/src/org/bouncycastle/crypto/tls/TlsUtils.java"
test "$(grep -Fc 'if (!HashAlgorithm.isPrivate(hashAlgorithm))' "$utils")" = 1
sed 's/if (!HashAlgorithm.isPrivate(hashAlgorithm))/if (hashAlgorithm >= HashAlgorithm.md5 \&\& hashAlgorithm <= HashAlgorithm.sha512)/' "$utils" > "$HERE/out/TlsUtils.java"
echo "Compiling $VERSION..."
"$JDK/javac" -nowarn -source 1.3 -target 1.3 -bootclasspath "$API" \
    -encoding UTF-8 -sourcepath "$SOCKET/src:$LIB/src" -d "$HERE/build" "$HERE"/src/*.java "$HERE"/src/boldhttps/*.java "$HERE/out/SessionRandom.java" "$HERE/out/TlsUtils.java"

python3 "$LIB/roots.py" "$HERE/build"

gdk-pixbuf-thumbnailer -s 56 "$HERE/icon.svg" "$HERE/build/icon.png"
echo "ProGuard..."
"$JDK/java" -jar "$PG" \
    -injars "$HERE/build" \
    -outjars "$HERE/out/boldmail.jar" \
    -libraryjars "$API" \
    -microedition -dontoptimize -dontwarn -dontnote -repackageclasses 'bm' \
    -keep 'public class BoldMail { *; }' -keep 'class * extends net.rim.device.api.ui.Screen { *; }' \
    >/dev/null

STUB="$HERE/out/.stub"; mkdir -p "$STUB"
cat > "$STUB/preverify" <<'EOS'
#!/usr/bin/env bash
out=""; inputs=()
while [ $# -gt 0 ]; do case "$1" in -d) out="$2"; shift 2;; -classpath|-cp) shift 2;; -*) shift;; @*) while read -r l; do inputs+=("$l"); done < "${1#@}"; shift;; *) inputs+=("$1"); shift;; esac; done
mkdir -p "$out"
for i in "${inputs[@]}"; do if [ -d "$i" ]; then cp -r "$i"/. "$out"/; elif [[ "$i" == *.jar || "$i" == *.zip ]]; then (cd "$out" && unzip -qo "$i"); else cp "$i" "$out"/; fi; done
EOS
chmod +x "$STUB/preverify"; cp "$SDK/bin/rapc.jar" "$STUB/rapc.jar"; export PATH="$STUB:$PATH"

cd "$HERE/out"
cat > boldmail.jad <<EOR
MIDlet-Name: BoldMail
MIDlet-Version: $VERSION
MIDlet-Vendor: Independent
MIDlet-Description: Native Gmail client for BlackBerry OS 7.1
MIDlet-Jar-URL: boldmail.jar
MIDlet-Jar-Size: $(stat -c %s boldmail.jar)
MicroEdition-Profile: MIDP-2.0
MicroEdition-Configuration: CLDC-1.1
MIDlet-1: BoldMail,icon.png,
RIM-MIDlet-Flags-1: 0
EOR

cp boldmail.jad boldmail.rapc
echo "RAPC..."
"$JDK/java" -jar "$STUB/rapc.jar" \
    import="$API" codename=boldmail boldmail.rapc boldmail.jar 2>&1 | tee "$HERE/out/rapc.log" | tail -8

echo "Built: $(ls -la boldmail.cod 2>/dev/null || echo 'FAILED')"
test -s boldmail.cod
# RAPC lists mandatory signatures in CSL. This app ships unsigned.
for required in *.csl; do
    if test -s "$required"; then
        echo "Cannot package unsigned BoldMail. RAPC requires signatures." >&2
        cat "$required" >&2
        exit 1
    fi
done
python3 "$HERE/package_ota.py"
cd "$HERE"
cp "$SOCKET/LICENSE" out/SocketTLS-LICENSE
sed -n '/^\/\*\*/,/^ \*\//p' "$SOCKET/src/org/bouncycastle/LICENSE.java" > out/BouncyCastle-LICENSE.txt
test -s out/BouncyCastle-LICENSE.txt
rm -f "BoldMail-${VERSION}-9900.zip"
sed 's/Bold Podcasts/BoldMail/g;s/BOLD PODCASTS/BOLDMAIL/g;s/boldhttps.bin/boldmail.bin/g;s/HTTPS/TLS/g;s/Skip this step if TLS already works/Skip this step if BoldMail has already imported its file/;s/open a show in .* on the Bold/run Test connections in BoldMail/' "$LIB/setup_https.html" > out/setup_https.html
sed 's/boldhttps.bin/boldmail.bin/g;s/Bold Podcasts/BoldMail/g;s/open a show in My podcasts/run Test connections in BoldMail/g' "$LIB/setup_https.py" > out/setup_https.py
zip -q -j "BoldMail-${VERSION}-9900.zip" out/ota/* out/*LICENSE* out/setup_https.* README.md TLS-OS71.md
