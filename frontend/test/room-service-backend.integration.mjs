import assert from "node:assert/strict";
import { FakeRoomServicePort } from "../src/testing/FakeRoomServicePort.mjs";
import { HttpRoomServiceAdapter } from "../src/infrastructure/HttpRoomServiceAdapter.mjs";
import { RoomUseCases } from "../src/application/RoomUseCases.mjs";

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

const movedState = await httpUseCases.playMove(roomCode, sessionId, {
    from: "e2",
    to: "e4",
    promotion: null,
});
assert.equal(movedState.recentMoves.length, 1);
assert.equal(movedState.sideToMove, "BLACK");

console.log("Fake and HTTP RoomUseCases passed; HTTP adapter reached the running backend.");
