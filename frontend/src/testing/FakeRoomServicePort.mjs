import { RoomServicePort } from "../application/RoomServicePort.mjs";

export class FakeRoomServicePort extends RoomServicePort {
    #responses;
    calls = [];

    constructor(responses = {}) {
        super();
        this.#responses = responses;
    }

    createRoom(alias) {
        return this.#record("createRoom", [alias]);
    }

    listOpenRooms() {
        return this.#record("listOpenRooms", []);
    }

    joinRoom(roomCode, alias) {
        return this.#record("joinRoom", [roomCode, alias]);
    }

    getRoomState(roomCode, playerSessionId) {
        return this.#record("getRoomState", [roomCode, playerSessionId]);
    }

    playMove(roomCode, playerSessionId, move) {
        return this.#record("playMove", [roomCode, playerSessionId, move]);
    }

    offerDraw(roomCode, playerSessionId) {
        return this.#record("offerDraw", [roomCode, playerSessionId]);
    }

    respondToDrawOffer(roomCode, playerSessionId, response) {
        return this.#record("respondToDrawOffer", [roomCode, playerSessionId, response]);
    }

    heartbeat(roomCode, playerSessionId) {
        return this.#record("heartbeat", [roomCode, playerSessionId]);
    }

    getGameHistory(gameId, playerSessionId) {
        return this.#record("getGameHistory", [gameId, playerSessionId]);
    }

    #record(operation, arguments_) {
        this.calls.push({ operation, arguments: arguments_ });
        return this.#responses[operation] ?? null;
    }
}
