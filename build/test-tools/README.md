# Headless test tools

Drive MOROway App (web, debug build) in headless Chromium to check changes in the running app:
screenshots, in-app text commands and measurements via temporary log lines.

Requirements: Linux, Chromium or Chrome, Node.js 22 or newer (built-in `WebSocket`), `python3`
(Pillow for `sheet.py`), plus the usual build requirements. The browser binary defaults to
`chromium`; set another one with the `CHROMIUM` environment variable, e.g.
`CHROMIUM=google-chrome build/test-tools/run_test.sh …`.

## Run

```bash
build/test-tools/run_test.sh loop/run '[["wait",9000],["click",800,684],["wait",2000],["cmd","trains start 1"],["wait",20000],["shot","after"]]'
```

This builds `web` in debug mode, serves `out/web/latest` on port 8765, starts Chromium with
DevTools on port 9333 (1600 × 800 px) and runs the steps. Screenshots and logs go to
`build/.cache/test-tools/` (ignored by git). A third argument sets the URL query, e.g.
`"mode=singleplayer&gui-3d=1"`. `SERVE=<folder>` serves an already built app instead of building,
e.g. an older version built from a tag for comparisons. `drive.mjs` ends after 600 s; set
`TIMEOUT=<seconds>` for longer runs (its log appears only at the end).

## Steps

| Step | Meaning |
| --- | --- |
| `["wait", ms]` | wait |
| `["click", x, y]` | click at screen position |
| `["hold", x, y, ms]` | press, hold, release |
| `["holdshot", x, y, ms, name]` | hold on an empty spot (shows all switches), screenshot, release |
| `["middrag", x, y, dx, dy, n, mods]` | middle-button drag by dx, dy in n steps (see notes) |
| `["twofinger", x, y, d, dx, dy, deg, scale, n]` | two-finger touch gesture (see notes) |
| `["key", key, ms, mods]` | hold an arrow key for ms; mods `"ctrl"`, `"shift"` or `"ctrl+shift"` |
| `["cmd", "trains start 1"]` | run an in-app text command (opened with `/`); output is logged |
| `["until", regex, timeoutMs]` | wait until a `DBG` log line matches |
| `["nav", url]` | navigate (e.g. to the same game with `gui-3d=1`; the saved game keeps switches) |
| `["reload"]` | reload the page (saved game is restored) |
| `["size", w, h, dpr]` | change the window size (default 1600 × 800), e.g. before a `reload`; optional device pixel ratio (default 1), e.g. 2 for sharp screenshots |
| `["eval", expression]` | evaluate JavaScript in the page and log the result (awaits promises) |
| `["metrics", label]` | log `METRICS <label> {…}`: main thread metrics (DevTools `Performance`), CPU ticks and memory of the browser's processes per type |
| `["profile", "start"]` / `["profile", "stop"]` | CPU profiles of the main thread and the worker, written as `<name>-main.cpuprofile` / `<name>-worker.cpuprofile` |
| `["shot", name]` | screenshot |

Useful text commands: `trains list`, `trains start <n>`, `trains stop <n>`, `trains turn <n>`,
`trains speed <n> <percent>`, `trains status <n>`, `switches list`,
`switches turn <name> <side>` (e.g. `switches turn outerUpperSiding left`).

## Teamplay

```bash
build/test-tools/teamplay_test.sh [scenario]
```

Tests teamplay in the running app against the teamplay server: the app is one player, a scripted
player in `teamplay_test.mjs` the other. A proxy between the app and the server cuts the app's
connections like Android does for an app in the background. Scenarios: 1 the creator in the
background while a teammate joins, 2 the creator leaves, 3 a joiner navigates away and back
(back-forward cache) or reloads, 4 a teammate leaves; default: all (about 1.5 minutes).

The server is compiled from its sources and runs on a Tomcat of its own in
`build/.cache/test-tools/teamplay/`; nothing is deployed. Set `TEAMPLAY_SERVER` to the server
project and `CATALINA_HOME` to the Tomcat installation, e.g.
`TEAMPLAY_SERVER=<server-project> CATALINA_HOME=<tomcat> build/test-tools/teamplay_test.sh`.
Requires a JDK. Server exceptions in its log fail the test. `CHROMIUM`, `SERVE` and `GPU` work as
for `run_test.sh`.

## Notes

- The debug build shows a notification at startup; after ~9 s, `["click",800,684]` closes it at
  the default size, and at any size
  `["eval","document.querySelector(\".server-note-button-no\")?.click()"]`.
- Clicks only reach the game inside the background area; trains on hidden track are controlled
  via text commands.
- Measurements: add a temporary `console.log("DBG… " + JSON.stringify(...))` in `scripting.ts`
  (e.g. where the main thread receives train data from the worker), run, evaluate the logged
  lines, then remove it again. `until` waits for such lines, which makes timing exact.
- The animation worker is attached too: its exceptions appear in the output like the page's,
  and `DBG` lines logged in `scripting_worker_animate.ts` count as well.
- `sheet.py` combines screenshots into a contact sheet for a quick look.
- `curve-tuner.html` tunes a cubic Bézier curve of the animation against the 2D background by
  eye: open it in a browser, drag the control points (or set them in the panel), copy the values.
  Defaults to the outer circle's right curve; others via
  `?points=x0,y0;x1,y1;x2,y2;x3,y3` (fractions of the board).
- Saved games across two builds (e.g. a migration): run both with one persistent browser profile
  (a `CHROMIUM` wrapper passing `--user-data-dir`). The service worker then serves the first build
  again; clear it before testing the second one:
  `["eval","(async () => { for (const r of await navigator.serviceWorker.getRegistrations())
  await r.unregister(); for (const k of await caches.keys()) await caches.delete(k); })()"]`,
  then `["reload"]`.
- 3D renders at only a few frames per second without a GPU, so anything that changes per frame
  (e.g. holding Ctrl + arrow to tilt) moves very slowly. `GPU=1 build/test-tools/run_test.sh …`
  renders with the GPU (Vulkan, about 60 frames per second).
- `twofinger`: two fingers at distance d around x, y; in n steps the centre moves by dx, dy, the
  fingers turn by deg degrees and their distance is scaled by scale. A move at scale 1 tilts the 3D
  view, a scale other than 1 pinches (zooms). `key` with `"ctrl"` on an arrow key tilts as well.
- `middrag` tilts the 3D view (bird's eye); it shows the hidden tracks outside the background in
  perspective. With mods `"shift"` it rotates the view instead.
