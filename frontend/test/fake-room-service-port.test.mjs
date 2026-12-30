import assert from "node:assert/strict";
import test from "node:test";
import { FakeRoomServicePort } from "../src/testing/FakeRoomServicePort.js";
import { RoomUseCases } from "../src/application/RoomUseCases.js";

class SharedStorage {
    #values = new Map();

    getItem(key) {
        return this.#values.get(key) ?? null;
    }

    setItem(key, value) {
        this.#values.set(key, value);
    }
}

test("two fake sessions can create, list and join a shared waiting room", async () => {
    const storage = new SharedStorage();
    const hostUseCases = new RoomUseCases(new FakeRoomServicePort({
        storage,
        sessionId: "host-session",
    }));
    const guestUseCases = new RoomUseCases(new FakeRoomServicePort({
        storage,
        sessionId: "guest-session",
    }));

    const created = await hostUseCases.createRoom("Ana");
    const rooms = await guestUseCases.listOpenRooms();
    assert.equal(rooms.length, 1);
    assert.equal(rooms[0].roomCode, created.roomCode);

    const selectedRoom = rooms[0];
    const joined = await guestUseCases.joinRoom(selectedRoom.roomCode, "Luis");
    assert.equal(joined.assignedSide, "BLACK");
    assert.equal((await guestUseCases.listOpenRooms()).length, 0);

    const state = await hostUseCases.getRoomState(created.roomCode, created.playerSessionId);
    assert.equal(state.status, "PLAYING");
    assert.equal(state.players.length, 2);
});

test("fake sessions can offer, reject and accept draw offers", async () => {
    const storage = new SharedStorage();
    const white = new RoomUseCases(new FakeRoomServicePort({ storage, sessionId: "white" }));
    const black = new RoomUseCases(new FakeRoomServicePort({ storage, sessionId: "black" }));
    const created = await white.createRoom("White");
    const joined = await black.joinRoom(created.roomCode, "Black");

    const offer = await white.offerDraw(created.roomCode, created.playerSessionId);
    assert.equal(offer.pendingDrawOfferFrom, "WHITE");

    const rejected = await black.respondToDrawOffer(
        created.roomCode,
        joined.playerSessionId,
        "REJECT",
    );
    assert.equal(rejected.pendingDrawOfferFrom, null);
    assert.equal(rejected.status, "PLAYING");

    await white.offerDraw(created.roomCode, created.playerSessionId);
    const accepted = await black.respondToDrawOffer(
        created.roomCode,
        joined.playerSessionId,
        "ACCEPT",
    );
    assert.equal(accepted.status, "FINISHED");
    assert.equal(accepted.resultCause, "AGREEMENT");
});

test("fake sessions can retrieve an authorized completed game history", async () => {
    const storage = new SharedStorage();
    const white = new RoomUseCases(new FakeRoomServicePort({ storage, sessionId: "white" }));
    const black = new RoomUseCases(new FakeRoomServicePort({ storage, sessionId: "black" }));
    const created = await white.createRoom("White");
    const joined = await black.joinRoom(created.roomCode, "Black");
    await white.offerDraw(created.roomCode, created.playerSessionId);
    await black.respondToDrawOffer(created.roomCode, joined.playerSessionId, "ACCEPT");

    const history = await white.getGameHistory(created.gameId, created.playerSessionId);
    assert.equal(history.gameId, created.gameId);
    assert.deepEqual(history.players, [
        { alias: "White", side: "WHITE" },
        { alias: "Black", side: "BLACK" },
    ]);
    assert.deepEqual(history.orderedMoves, []);
    assert.equal(history.status, "FINISHED");
    assert.equal(history.result, "DRAW");
    assert.equal(history.resultCause, "AGREEMENT");
    assert.equal(typeof history.timestamps.createdAt, "string");
    assert.equal(typeof history.timestamps.finishedAt, "string");
    assert.throws(
        () => black.getGameHistory(created.gameId, "outsider"),
        { code: "invalid_session" },
    );
    assert.deepEqual(await black.getGameHistoryByRoom(created.roomCode), history);
});

test("fake refuses fabricated legal moves and unfinished public history", async () => {
    const storage = new SharedStorage();
    const fake = new RoomUseCases(new FakeRoomServicePort({ storage, sessionId: "white" }));
    const created = await fake.createRoom("White");
    assert.throws(() => fake.getLegalMoves(created.roomCode, created.playerSessionId, "e2"),
        { code: "legal_moves_unsupported" });
    assert.throws(() => fake.getGameHistoryByRoom(created.roomCode), { code: "game_not_finished" });
    assert.throws(() => fake.getGameHistoryByRoom("NOPE"), { code: "room_not_found" });
});
