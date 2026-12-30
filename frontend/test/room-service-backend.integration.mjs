import assert from "node:assert/strict";
import { FakeRoomServicePort } from "../src/testing/FakeRoomServicePort.js";
import { HttpRoomServiceAdapter } from "../src/infrastructure/HttpRoomServiceAdapter.js";
import { RoomUseCases } from "../src/application/RoomUseCases.js";

const baseUrl = process.env.CHESS_API_URL;
if (!baseUrl) {
    throw new Error("Set CHESS_API_URL to the running backend URL before this integration test");
}

const fakeUseCases = new RoomUseCases(new FakeRoomServicePort({
    createRoom: {
        roomCode: "FAKE01",
        gameId: "fake-game",
        playerSessionId: "fake-session",
        assignedSide: "WHITE",
    },
}));
const httpUseCases = new RoomUseCases(new HttpRoomServiceAdapter({ baseUrl }));

const fakeCreatedRoom = await fakeUseCases.createRoom("Fake");
const createdRoom = await httpUseCases.createRoom(`Integration-${Date.now()}`);
assert.deepEqual(Object.keys(createdRoom).sort(), Object.keys(fakeCreatedRoom).sort());
assert.equal(typeof createdRoom.roomCode, "string");
assert.equal(typeof createdRoom.gameId, "string");
assert.equal(typeof createdRoom.playerSessionId, "string");
assert.equal(createdRoom.assignedSide, fakeCreatedRoom.assignedSide);

const roomCode = createdRoom.roomCode;
const sessionId = createdRoom.playerSessionId;
const rooms = await httpUseCases.listOpenRooms();
assert.ok(rooms.some((room) => room.roomCode === roomCode));

const joinedRoom = await httpUseCases.joinRoom(roomCode, `Guest-${Date.now()}`);
const roomState = await httpUseCases.getRoomState(roomCode, sessionId);
assert.equal(joinedRoom.roomCode, roomCode);
assert.equal(roomState.status, "PLAYING");
assert.equal(roomState.position.pieces.length, 32);

const guestState = await httpUseCases.getRoomState(roomCode, joinedRoom.playerSessionId);
assert.deepEqual(guestState.position, roomState.position);
assert.equal(guestState.status, "PLAYING");

const legalMoves = await httpUseCases.getLegalMoves(roomCode, sessionId, "e2");
assert.deepEqual(legalMoves.moves.map((move) => move.to).sort(), ["e3", "e4"]);
await assert.rejects(
    () => httpUseCases.getLegalMoves(roomCode, joinedRoom.playerSessionId, "e7"),
    { status: 409, code: "not_your_turn" },
);
await assert.rejects(
    () => httpUseCases.getGameHistoryByRoom(roomCode),
    { status: 409, code: "game_not_finished" },
);

await httpUseCases.heartbeat(roomCode, sessionId);
await httpUseCases.heartbeat(roomCode, joinedRoom.playerSessionId);
const presenceState = await httpUseCases.getRoomState(roomCode, sessionId);
assert.equal(presenceState.opponentPresence, "ONLINE");

const offeredState = await httpUseCases.offerDraw(roomCode, sessionId);
assert.equal(offeredState.pendingDrawOfferFrom, "WHITE");
const guestOfferState = await httpUseCases.getRoomState(roomCode, joinedRoom.playerSessionId);
assert.equal(guestOfferState.pendingDrawOfferFrom, "WHITE");

const rejectedState = await httpUseCases.respondToDrawOffer(
    roomCode,
    joinedRoom.playerSessionId,
    "REJECT",
);
assert.equal(rejectedState.pendingDrawOfferFrom, null);
assert.equal(rejectedState.status, "PLAYING");

const movedState = await httpUseCases.playMove(roomCode, sessionId, {
    from: "e2",
    to: "e4",
    promotion: null,
});
assert.equal(movedState.recentMoves.length, 1);
assert.equal(movedState.sideToMove, "BLACK");
const guestMovedState = await httpUseCases.getRoomState(roomCode, joinedRoom.playerSessionId);
assert.deepEqual(guestMovedState.position, movedState.position);
assert.equal(guestMovedState.recentMoves.length, 1);

await httpUseCases.offerDraw(roomCode, joinedRoom.playerSessionId);
const hostOfferState = await httpUseCases.getRoomState(roomCode, sessionId);
assert.equal(hostOfferState.pendingDrawOfferFrom, "BLACK");
const acceptedState = await httpUseCases.respondToDrawOffer(roomCode, sessionId, "ACCEPT");
assert.equal(acceptedState.status, "FINISHED");
assert.equal(acceptedState.resultCause, "AGREEMENT");
const finalGuestState = await httpUseCases.getRoomState(roomCode, joinedRoom.playerSessionId);
assert.equal(finalGuestState.status, "FINISHED");
assert.equal(finalGuestState.resultCause, "AGREEMENT");

const history = await httpUseCases.getGameHistory(createdRoom.gameId, sessionId);
assert.equal(history.gameId, createdRoom.gameId);
assert.deepEqual(history.players.map(({ alias, side }) => side), ["WHITE", "BLACK"]);
assert.deepEqual(history.orderedMoves.map(({ ply, from, to }) => ({ ply, from, to })), [
    { ply: 1, from: "e2", to: "e4" },
]);
assert.equal(history.status, "FINISHED");
assert.equal(history.result, "DRAW");
assert.equal(history.resultCause, "AGREEMENT");
assert.equal(typeof history.timestamps.createdAt, "string");
assert.equal(typeof history.timestamps.finishedAt, "string");
assert.deepEqual(
    await httpUseCases.getGameHistory(createdRoom.gameId, joinedRoom.playerSessionId),
    history,
);
assert.deepEqual(await httpUseCases.getGameHistoryByRoom(roomCode), history);

console.log("HTTP adapter, legal moves, shared history and two-player backend flow passed.");
