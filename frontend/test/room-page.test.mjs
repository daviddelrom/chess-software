import assert from "node:assert/strict";
import { test } from "node:test";
import { RoomPage } from "../src/application/RoomPage.js";
import { SavedRooms } from "../src/application/SavedRooms.js";

class Element {
    constructor() {
        this.children = [];
        this.dataset = {};
        this.hidden = false;
        this.value = "";
        this.textContent = "";
        this.className = "";
        this.listeners = {};
        this.classList = {
            add: (name) => { this.className += ` ${name}`; },
            contains: (name) => this.className.split(" ").includes(name),
        };
    }
    addEventListener(type, handler) { this.listeners[type] = handler; }
    dispatch(type, target = this) { this.listeners[type]?.({ target, preventDefault() {} }); }
    append(...children) { this.children.push(...children); }
    replaceChildren(...children) { this.children = children; }
    setAttribute() {}
    closest(selector) {
        const key = { "[data-square]": "square", "[data-room-code]": "roomCode",
            "[data-saved-index]": "savedIndex", "[data-promotion]": "promotion" }[selector];
        return key && this.dataset[key] !== undefined ? this : null;
    }
    querySelectorAll(selector) {
        if (selector === "[data-promotion]") return this.children.filter((child) => child.dataset.promotion);
        return [];
    }
}

class Storage {
    data = new Map();
    getItem(key) { return this.data.get(key) ?? null; }
    setItem(key, value) { this.data.set(key, value); }
}

function setup(service, storage = new Storage()) {
    globalThis.HTMLElement = Element;
    globalThis.document = { createElement: () => new Element() };
    const root = new Element();
    root.ownerDocument = { defaultView: { localStorage: storage, addEventListener() {} } };
    const elements = new Map();
    root.querySelector = (selector) => {
        if (!elements.has(selector)) elements.set(selector, new Element());
        return elements.get(selector);
    };
    const get = (id) => root.querySelector(`#${id}`);
    for (const piece of ["QUEEN", "ROOK", "BISHOP", "KNIGHT"]) {
        const button = new Element();
        button.dataset.promotion = piece;
        get("promotion-choice").append(button);
    }
    const page = new RoomPage(root, service);
    return { page, get, storage };
}

const tick = () => new Promise((resolve) => setImmediate(resolve));
const initialState = (sideToMove = "WHITE") => ({
    status: "PLAYING", sideToMove, pendingDrawOfferFrom: null, recentMoves: [],
    position: { pieces: [{ square: "e2", color: "WHITE", type: "PAWN" },
        { square: "a7", color: "BLACK", type: "PAWN" }] },
});
const created = { roomCode: "ABC123", gameId: "game1", playerSessionId: "secret", assignedSide: "WHITE" };
function service(overrides = {}) {
    return { createRoom: async () => created, listOpenRooms: async () => [],
        getRoomState: async () => initialState(), getLegalMoves: async () => ({ moves: [] }),
        heartbeat: async () => ({}), ...overrides };
}
async function enter(ui) {
    await ui.page.start();
    ui.get("player-alias").value = "Ana";
    ui.get("nickname-form").dispatch("submit");
    await tick();
    ui.get("create-room-form").dispatch("submit");
    await tick();
}
function square(ui, coordinate) {
    return ui.get("chessboard").children.find((item) => item.dataset.square === coordinate);
}
function clickSquare(ui, coordinate) { ui.get("chessboard").dispatch("click", square(ui, coordinate)); }

test("saved rooms survive reload and retain both sessions", () => {
    const storage = new Storage();
    const saved = new SavedRooms(storage);
    saved.save({ ...created, side: "WHITE" });
    saved.save({ ...created, playerSessionId: "other", side: "BLACK" });
    assert.equal(new SavedRooms(storage).list().length, 2);
});

test("unreadable saved records are reported and never overwritten", () => {
    const key = "chess.savedRooms.v1";
    for (const value of ["broken json", "{}", JSON.stringify([{ roomCode: "ABC123" }]),
        JSON.stringify([{ roomCode: "ABC123", gameId: "game1", playerSessionId: "secret", side: "WHITE" }, null])]) {
        const storage = new Storage();
        storage.setItem(key, value);
        const saved = new SavedRooms(storage);
        assert.throws(() => saved.list(), { code: "storage_invalid" });
        assert.throws(() => saved.save({ ...created, side: "WHITE" }), { code: "storage_invalid" });
        assert.equal(storage.getItem(key), value);
    }
});

test("storage access failures are reported without attempting to write unreadable data", () => {
    let writes = 0;
    const saved = new SavedRooms({
        getItem() { throw new Error("blocked"); },
        setItem() { writes++; },
    });
    assert.throws(() => saved.list(), { code: "storage_unavailable" });
    assert.throws(() => saved.save({ ...created, side: "WHITE" }), { code: "storage_unavailable" });
    assert.equal(writes, 0);
    assert.throws(() => new SavedRooms(null).list(), { code: "storage_unavailable" });
    const writeBlocked = new SavedRooms({ getItem: () => null, setItem() { throw new Error("full"); } });
    assert.throws(() => writeBlocked.save({ ...created, side: "WHITE" }), { code: "storage_unavailable" });
});

test("corrupt storage warns on startup and remains intact while creating and using a room", async () => {
    const storage = new Storage();
    storage.setItem("chess.savedRooms.v1", "broken json");
    const ui = setup(service(), storage);
    await enter(ui);
    assert.equal(ui.get("storage-warning").hidden, false);
    assert.match(ui.get("storage-warning").textContent, /no son válidos/);
    assert.equal(storage.getItem("chess.savedRooms.v1"), "broken json");
    assert.equal(ui.get("room-panel").hidden, false);
    ui.get("return-lobby").dispatch("click");
    await tick();
    assert.equal(ui.get("lobby").hidden, false);
    assert.match(ui.get("saved-rooms").children[0].textContent, /No se pueden cargar/);
    ui.page.stop();
});

test("unavailable storage warns while the room and code history remain usable", async () => {
    let writes = 0;
    const ui = setup(service({ getGameHistoryByRoom: async () => ({
        players: [], timestamps: {}, orderedMoves: [],
    }) }), {
        getItem() { throw new Error("blocked"); },
        setItem() { writes++; },
    });
    await enter(ui);
    assert.equal(ui.get("room-panel").hidden, false);
    assert.equal(ui.get("storage-warning").hidden, false);
    assert.match(ui.get("storage-warning").textContent, /No se puede acceder/);
    assert.equal(writes, 0);
    ui.get("return-lobby").dispatch("click");
    await tick();
    ui.get("history-room-code").value = "ABC123";
    ui.get("history-code-form").dispatch("submit");
    await tick();
    assert.equal(ui.get("history-panel").hidden, false);
    ui.page.stop();
});

test("nickname precedes lobby; white sees authoritative highlights only for own pieces", async () => {
    const calls = [];
    const ui = setup(service({ getLegalMoves: async (...args) => {
        calls.push(args);
        return { moves: [{ from: "e2", to: "e4", promotion: null }] };
    } }));
    await ui.page.start();
    ui.get("nickname-form").dispatch("submit");
    assert.equal(ui.get("error-message").hidden, false);
    ui.get("player-alias").value = "Ana";
    ui.get("nickname-form").dispatch("submit");
    await tick();
    ui.get("create-room-form").dispatch("submit");
    await tick();
    assert.equal(ui.get("lobby").hidden, true);
    assert.equal(ui.get("chessboard").children[0].dataset.square, "a8");
    assert.match(ui.get("turn-status").textContent, /Tu turno/);
    clickSquare(ui, "a7");
    await tick();
    assert.equal(calls.length, 0);
    clickSquare(ui, "e2");
    await tick();
    assert.equal(calls.length, 1);
    assert.ok(square(ui, "e4").classList.contains("square-legal"));
    assert.equal(square(ui, "e3").classList.contains("square-legal"), false);
    ui.page.stop();
});

test("black orientation and opponent turn prevent selection", async () => {
    let legalCalls = 0;
    const ui = setup(service({ createRoom: async () => ({ ...created, assignedSide: "BLACK" }),
        getLegalMoves: async () => { legalCalls++; return { moves: [] }; } }));
    await enter(ui);
    assert.equal(ui.get("chessboard").children[0].dataset.square, "h1");
    assert.equal(ui.get("chessboard").children.at(-1).dataset.square, "a8");
    assert.match(ui.get("turn-status").textContent, /Turno del rival/);
    clickSquare(ui, "a7");
    await tick();
    assert.equal(legalCalls, 0);
    ui.page.stop();
});

test("promotion requires an explicit legal choice", async () => {
    const moves = [];
    const ui = setup(service({
        getLegalMoves: async () => ({ moves: ["QUEEN", "KNIGHT"].map((promotion) =>
            ({ from: "e2", to: "e8", promotion })) }),
        playMove: async (room, session, move) => { moves.push(move); return initialState("BLACK"); },
    }));
    await enter(ui);
    clickSquare(ui, "e2");
    await tick();
    clickSquare(ui, "e8");
    assert.equal(moves.length, 0);
    assert.equal(ui.get("promotion-choice").hidden, false);
    const knight = ui.get("promotion-choice").children.find((button) => button.dataset.promotion === "KNIGHT");
    ui.get("promotion-choice").dispatch("click", knight);
    await tick();
    assert.deepEqual(moves, [{ from: "e2", to: "e8", promotion: "KNIGHT" }]);
    ui.page.stop();
});

test("invalid moves are reported without describing the application as a demonstration", async () => {
    const ui = setup(service({
        getLegalMoves: async () => ({ moves: [{ from: "e2", to: "e4", promotion: null }] }),
        playMove: async () => { throw { code: "invalid_move" }; },
    }));
    await enter(ui);
    clickSquare(ui, "e2");
    await tick();
    clickSquare(ui, "e4");
    await tick();
    assert.equal(ui.get("error-message").textContent, "El movimiento no es válido.");
    ui.page.stop();
});

test("lobby history uses room code, displays errors, and ignores results after entering a room", async () => {
    let resolveHistory;
    let requested;
    const ui = setup(service({ getGameHistoryByRoom: (code) => {
        requested = code;
        return new Promise((resolve) => { resolveHistory = resolve; });
    } }));
    await ui.page.start();
    ui.get("player-alias").value = "Ana";
    ui.get("nickname-form").dispatch("submit");
    await tick();
    ui.get("history-room-code").value = "abc123";
    ui.get("history-code-form").dispatch("submit");
    assert.equal(requested, "ABC123");
    ui.get("create-room-form").dispatch("submit");
    await tick();
    resolveHistory({ players: [], timestamps: {}, orderedMoves: [] });
    await tick();
    assert.equal(ui.get("history-panel").hidden, true);
    ui.get("return-lobby").dispatch("click");
    await tick();
    assert.equal(ui.get("lobby").hidden, false);
    assert.equal(new SavedRooms(ui.storage).list().length, 1);
    ui.page.stop();

    const failing = setup(service({ getGameHistoryByRoom: async () => { throw { code: "game_not_finished" }; } }));
    await failing.page.start();
    failing.get("player-alias").value = "Ana";
    failing.get("nickname-form").dispatch("submit");
    await tick();
    failing.get("history-room-code").value = "ABC123";
    failing.get("history-code-form").dispatch("submit");
    await tick();
    assert.match(failing.get("error-message").textContent, /todavía no ha terminado/);
    assert.equal(failing.get("history-panel").hidden, true);
});

test("stale legal-move results do not leak across screens", async () => {
    let resolveMoves;
    const ui = setup(service({ getLegalMoves: () => new Promise((resolve) => { resolveMoves = resolve; }) }));
    await enter(ui);
    clickSquare(ui, "e2");
    ui.get("return-lobby").dispatch("click");
    resolveMoves({ moves: [{ from: "e2", to: "e4", promotion: null }] });
    await tick();
    assert.equal(ui.get("room-panel").hidden, true);
    assert.equal(ui.get("lobby").hidden, false);
    ui.page.stop();
});

test("saved room history can be reopened without displaying the session", async () => {
    const storage = new Storage();
    new SavedRooms(storage).save({ ...created, side: "WHITE" });
    const history = { players: [{ alias: "Ana", side: "WHITE" }], result: "DRAW",
        resultCause: "AGREEMENT", timestamps: {}, orderedMoves: [] };
    const codes = [];
    const ui = setup(service({ getGameHistoryByRoom: async (code) => { codes.push(code); return history; } }), storage);
    await ui.page.start();
    ui.get("player-alias").value = "Ana";
    ui.get("nickname-form").dispatch("submit");
    await tick();
    const item = ui.get("saved-rooms").children[0];
    assert.equal(item.children[0].textContent.includes("secret"), false);
    const button = item.children.find((child) => child.dataset.action === "history");
    ui.get("saved-rooms").dispatch("click", button);
    await tick();
    assert.deepEqual(codes, ["ABC123"]);
    assert.equal(ui.get("history-panel").hidden, false);
    assert.match(ui.get("history-players").textContent, /Ana/);
    assert.match(ui.get("history-result").textContent, /Tablas/);
    ui.page.stop();
});

test("saved room reopens after returning to the lobby", async () => {
    const calls = [];
    const ui = setup(service({ getRoomState: async (...args) => { calls.push(args); return initialState(); } }));
    await enter(ui);
    ui.get("return-lobby").dispatch("click");
    await tick();
    const open = ui.get("saved-rooms").children[0].children.find((child) => child.dataset.action === "open");
    ui.get("saved-rooms").dispatch("click", open);
    await tick();
    assert.deepEqual(calls, [["ABC123", "secret"], ["ABC123", "secret"]]);
    assert.equal(ui.get("lobby").hidden, true);
    assert.equal(ui.get("room-panel").hidden, false);
    ui.page.stop();
});
