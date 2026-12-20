#!/bin/bash
# Build the web platform in debug mode and test teamplay with teamplay_test.mjs against the teamplay
# server, compiled from its sources and run on a Tomcat of its own (nothing is deployed).
# usage: build/test-tools/teamplay_test.sh [scenario]
#   scenario: 1, 2, 3 or 4 (default: all), see teamplay_test.mjs
# Required: TEAMPLAY_SERVER, the server project, and CATALINA_HOME, the Tomcat installation.
# CHROMIUM, SERVE and GPU as in run_test.sh.
CHROMIUM=${CHROMIUM:-chromium}
GPU_FLAGS=()
if [ -n "$GPU" ]; then
    GPU_FLAGS=(--enable-gpu --ignore-gpu-blocklist --use-angle=vulkan)
fi
TOOLS=$(cd "$(dirname "$0")" && pwd)
REPO=$(cd "$TOOLS/../.." && pwd)
OUT=$REPO/build/.cache/test-tools/teamplay
if [ -z "$TEAMPLAY_SERVER" ] || [ -z "$CATALINA_HOME" ]; then
    echo "TEAMPLAY_SERVER and CATALINA_HOME have to be set" >&2
    exit 1
fi
PORT_HTTP=8765
PORT_DEVTOOLS=9333
PORT_TOMCAT=8790
rm -rf "${OUT:?}"
mkdir -p "$OUT"/web "$OUT"/tomcat/{conf,logs,temp,work,webapps/ROOT/WEB-INF/{classes,lib}}

# App: a copy whose server link points to the proxy in teamplay_test.mjs, unencrypted also in a
# release build
if [ -z "$SERVE" ]; then
    (cd "$REPO/build" && bash build.sh -p web -d 1 2>&1 | tail -1)
fi
cp -aL "${SERVE:-$REPO/out/web/latest}"/. "$OUT/web/" || exit 1
sed -i -e 's#protocol + "://[^"]*"#protocol + "://127.0.0.1:8791"#' \
    -e 's#\["WebSocket"\] = "wss"#["WebSocket"] = "ws"#' "$OUT/web/src/jsm/common/web_tools.js"

# Server
BASE=$OUT/tomcat
cp "$CATALINA_HOME"/conf/{server.xml,web.xml,context.xml,catalina.properties,logging.properties} \
    "$BASE/conf/"
sed -i "s/port=\"8005\"/port=\"-1\"/; s/port=\"8080\"/port=\"$PORT_TOMCAT\"/" \
    "$BASE/conf/server.xml"
LIB=$BASE/webapps/ROOT/WEB-INF/lib
cp "$TEAMPLAY_SERVER"/src/main/webapp/WEB-INF/lib/*.jar "$LIB/" || exit 1
javac -d "$BASE/webapps/ROOT/WEB-INF/classes" -cp "$CATALINA_HOME/lib/*:$LIB/*" \
    $(find "$TEAMPLAY_SERVER/src/main/java" -name "*.java") || exit 1
java -Dcatalina.base="$BASE" -Dcatalina.home="$CATALINA_HOME" -Djava.io.tmpdir="$BASE/temp" \
    -cp "$CATALINA_HOME/bin/bootstrap.jar:$CATALINA_HOME/bin/tomcat-juli.jar" \
    org.apache.catalina.startup.Bootstrap start >"$BASE/logs/catalina.out" 2>&1 &
TOMCAT=$!

cd "$OUT/web" || exit 1
python3 -m http.server $PORT_HTTP --bind 127.0.0.1 >"$OUT/http.log" 2>&1 &
SERVER=$!
("$CHROMIUM" --headless=new "${GPU_FLAGS[@]}" --remote-debugging-port=$PORT_DEVTOOLS \
    --no-first-run about:blank >"$OUT/chrome.log" 2>&1 &)
sleep 4
for _ in $(seq 30); do
    grep -q "Server startup" "$BASE/logs/catalina.out" && break
    sleep 1
done
node "$TOOLS/teamplay_test.mjs" $PORT_DEVTOOLS "http://127.0.0.1:$PORT_HTTP/" \
    "ws://127.0.0.1:$PORT_TOMCAT/moroway-app-java/" "$1"
RESULT=$?
kill $SERVER $TOMCAT
wait $TOMCAT 2>/dev/null
# Exceptions in the server show up only in its log
if grep "Exception" "$BASE/logs/catalina.out"; then
    echo "server exceptions: see $BASE/logs/catalina.out"
    RESULT=1
fi
exit $RESULT
