// Teamplay in the running app: the app (headless Chromium) is one player, a scripted player here
// is the other. A TCP proxy between the app and the server can cut the app's connections like
// Android does for an app in the background.
// usage: node teamplay_test.mjs <devtools-port> <app-url> <server-url> [scenario]
// The app's server link has to point to the proxy (127.0.0.1:8791); every connection to it goes
// to the server's path. Scenarios: 1, 2, 3, 4 (default: all). Closes the browser at the end.
import net from "node:net";

const [port, app, server, scenario] = process.argv.slice(2);
const PROXY = 8791;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
let failures = 0;
function check(label, ok, detail = "") {
    console.log(`${ok ? "OK  " : "FAIL"} ${label}${detail ? " " + detail : ""}`);
    if (!ok) failures++;
}

// proxy
const serverUrl = new URL(server);
const proxied = new Set();
let connections = 0;
const proxy = net.createServer((client) => {
    connections++;
    client.once("data", (first) => {
        const upstream = net.connect(serverUrl.port, serverUrl.hostname, () => {
            upstream.write(first.toString("latin1").replace(/^GET \S+/, `GET ${serverUrl.pathname}`), "latin1");
            client.pipe(upstream);
            upstream.pipe(client);
        });
        proxied.add(client).add(upstream);
        const drop = () => [client, upstream].forEach((s) => (s.destroy(), proxied.delete(s)));
        client.on("error", drop).on("close", drop);
        upstream.on("error", drop).on("close", drop);
    });
});
proxy.listen(PROXY, "127.0.0.1");
function cutConnections() {
    proxied.forEach((s) => s.destroy());
    proxied.clear();
}

// browser
const page = (await (await fetch(`http://127.0.0.1:${port}/json/list`)).json()).find((t) => t.type === "page");
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((r) => ws.addEventListener("open", r));
let id = 0;
const pending = new Map();
ws.addEventListener("message", (e) => {
    const m = JSON.parse(e.data);
    if (pending.has(m.id)) {
        pending.get(m.id)(m);
        pending.delete(m.id);
    }
});
function send(method, params = {}) {
    ws.send(JSON.stringify({id: ++id, method, params}));
    return new Promise((r) => pending.set(id, r));
}
async function evaluate(expression) {
    const out = await send("Runtime.evaluate", {expression, returnByValue: true, awaitPromise: true});
    return out.result?.result?.value;
}
async function until(expression, timeout) {
    const end = Date.now() + timeout;
    while (Date.now() < end) {
        if (await evaluate(expression)) return true;
        await sleep(250);
    }
    return false;
}
const shown = (selector) => `!!document.querySelector("${selector}")?.offsetParent`;
async function open(query) {
    await send("Page.navigate", {url: "about:blank"});
    await sleep(500);
    await send("Page.navigate", {url: app + "?" + query});
}
// the app in the background, as far as the page can tell
async function setHidden(hidden) {
    await evaluate(
        hidden
            ? `Object.defineProperty(document, "visibilityState", {configurable: true, get: () => "hidden"}); document.dispatchEvent(new Event("visibilitychange"))`
            : `delete document.visibilityState; document.dispatchEvent(new Event("visibilitychange"))`
    );
}

// scripted player
class Player {
    constructor(name) {
        this.name = name;
        this.msgs = [];
        this.waiters = [];
        this.closed = false;
    }
    open() {
        return new Promise((resolve, reject) => {
            this.ws = new WebSocket(server);
            this.ws.onopen = () => resolve(this);
            this.ws.onerror = (e) => reject(e);
            this.ws.onclose = () => (this.closed = true);
            this.ws.onmessage = (m) => {
                const json = JSON.parse(m.data);
                this.msgs.push(json);
                this.waiters = this.waiters.filter((w) => !w(json));
            };
        });
    }
    send(mode, data) {
        this.ws.send(JSON.stringify({mode, data}));
    }
    close() {
        this.ws.close();
    }
    // the next message of this mode, null after the timeout
    next(mode, timeout = 3000) {
        const i = this.msgs.findIndex((m) => m.mode === mode);
        if (i >= 0) return Promise.resolve(this.msgs.splice(i, 1)[0]);
        return new Promise((resolve) => {
            const t = setTimeout(() => {
                this.waiters = this.waiters.filter((w) => w !== waiter);
                resolve(null);
            }, timeout);
            const waiter = (json) => {
                if (json.mode !== mode) return false;
                clearTimeout(t);
                this.msgs.splice(this.msgs.indexOf(json), 1);
                resolve(json);
                return true;
            };
            this.waiters.push(waiter);
        });
    }
    async hello() {
        await this.open();
        this.send("hello", "11");
        await this.next("hello");
        this.send("init", this.name);
        await this.next("init");
        return this;
    }
}
async function appCreates(name) {
    await open(`mode=multiplayer&playername=${name}`);
    check(`${name} (app) shows the game link`, await until(`!!document.querySelector("#setup-start-gamelink")?.textContent && ${shown("#setup-start")}`, 20000));
    const link = new URL(await evaluate(`document.querySelector("#setup-start-gamelink").textContent`));
    // Debug builds link with query parameters, release builds with the path /<id>/<key>
    const [id, key] = link.searchParams.has("id") ? [link.searchParams.get("id"), link.searchParams.get("key")] : link.pathname.split("/").filter((part) => part);
    return {id: Number(id), key};
}
async function playerCreates(name) {
    const player = await new Player(name).hello();
    player.send("connect");
    return [player, JSON.parse((await player.next("connect")).data)];
}

// 1: the creator shares the link in the background for longer than the reconnect tries last
if (!scenario || scenario === "1") {
    console.log("1: creator in the background, connection cut, teammate joins meanwhile");
    const game = await appCreates("Alice");
    await setHidden(true);
    cutConnections();
    await sleep(10000);
    const bob = await new Player("Bob").hello();
    bob.send("join", JSON.stringify(game));
    check("bob joins while alice is away", (await bob.next("join"))?.errorLevel === 0);
    await sleep(40000);
    check("app has not given up after 50 s", !(await evaluate(shown("#setup-create"))));
    await setHidden(false);
    check("app back: start screen for a team of 2", await until(`${shown("#game-start")} && document.querySelector("#game-start-text").textContent.includes("2")`, 15000));
    bob.send("start");
    check("app starts on its own (autoJoin)", await until(shown("#game-gameplay"), 10000));
    check("bob gets run", (await bob.next("start"))?.data === "wait" && (await bob.next("start", 5000))?.data === "run");
    bob.close();
}

// 2: the creator leaves on purpose from the link screen
if (!scenario || scenario === "2") {
    console.log("2: creator leaves with the exit button");
    const game = await appCreates("Alice");
    await evaluate(`document.querySelector("#setup-exit").click()`);
    await sleep(1500);
    const carol = await new Player("Carol").hello();
    carol.send("join", JSON.stringify(game));
    check("game gone at once", (await carol.next("join"))?.errorLevel === 2);
    carol.close();
}

// 3a: a joiner navigates away by accident and comes back: the page from the back-forward cache
// rejoins
if (!scenario || scenario === "3") {
    console.log("3a: joiner navigates away and back");
    const [alice, game] = await playerCreates("Alice");
    await open(`mode=multiplayer&id=${game.id}&key=${game.key}&playername=Bob`);
    check("bob (app) on the start screen", await until(shown("#game-start"), 20000));
    await alice.next("join");
    const connectionsBefore = connections;
    await send("Page.navigate", {url: app + "LICENSE"});
    check("alice gets no leave", (await alice.next("leave", 3000)) === null && !alice.closed);
    const history = (await send("Page.getNavigationHistory")).result;
    await send("Page.navigateToHistoryEntry", {entryId: history.entries[history.currentIndex - 1].id});
    check("bob (app) back on the start screen", await until(shown("#game-start"), 6000));
    await sleep(8000);
    check("bob (app) opened a new connection after coming back", connections > connectionsBefore);
    alice.send("start");
    await alice.next("start");
    check("bob (app) rejoined: starts on its own, alice gets run", (await alice.next("start", 10000))?.data === "run" && (await until(shown("#game-gameplay"), 5000)));
    alice.close();
    await sleep(300);
}

// 3b: a joiner reloads the page: no way back, the game ends at once
if (!scenario || scenario === "3") {
    console.log("3b: joiner reloads the page");
    const [alice, game] = await playerCreates("Alice");
    await open(`mode=multiplayer&id=${game.id}&key=${game.key}&playername=Bob`);
    check("bob (app) on the start screen", await until(shown("#game-start"), 20000));
    await alice.next("join");
    await send("Page.reload");
    const left = await alice.next("leave", 3000);
    check("alice told bob left, game ends", left?.errorLevel === 2 && left?.sessionName === "Bob");
    await sleep(500);
    check("alice closed", alice.closed);
}

// 4: the app learns at once that a teammate left before the start
if (!scenario || scenario === "4") {
    console.log("4: teammate leaves, app ends at once");
    const game = await appCreates("Alice");
    const bob = await new Player("Bob").hello();
    bob.send("join", JSON.stringify(game));
    await bob.next("join");
    check("app on the start screen", await until(shown("#game-start"), 5000));
    bob.send("leave");
    bob.close();
    check("app shows the new game link within 2 s", await until(shown("#setup-create"), 2000));
}

console.log(failures ? `${failures} FAILED` : "all passed");
await send("Browser.close");
ws.close();
proxy.close();
process.exit(failures ? 1 : 0);
