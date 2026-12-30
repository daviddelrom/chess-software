const operations = [
    "createRoom",
    "listOpenRooms",
    "joinRoom",
    "getRoomState",
    "playMove",
    "offerDraw",
    "respondToDrawOffer",
    "heartbeat",
    "getGameHistory",
    "getLegalMoves",
    "getGameHistoryByRoom",
];

export class RoomUseCases {
    #roomServicePort;

    constructor(roomServicePort) {
        if (roomServicePort === null
                || typeof roomServicePort !== "object"
                || !operations.every((operation) => typeof roomServicePort[operation] === "function")) {
            throw new TypeError("roomServicePort must implement all RoomServicePort operations");
        }
        this.#roomServicePort = roomServicePort;
    }

    createRoom(alias) {
        return this.#roomServicePort.createRoom(alias);
    }

    listOpenRooms() {
        return this.#roomServicePort.listOpenRooms();
    }

    joinRoom(roomCode, alias) {
        return this.#roomServicePort.joinRoom(roomCode, alias);
    }

    getRoomState(roomCode, playerSessionId) {
        return this.#roomServicePort.getRoomState(roomCode, playerSessionId);
    }

    playMove(roomCode, playerSessionId, move) {
        return this.#roomServicePort.playMove(roomCode, playerSessionId, move);
    }

    offerDraw(roomCode, playerSessionId) {
        return this.#roomServicePort.offerDraw(roomCode, playerSessionId);
    }

    respondToDrawOffer(roomCode, playerSessionId, response) {
        return this.#roomServicePort.respondToDrawOffer(roomCode, playerSessionId, response);
    }

    heartbeat(roomCode, playerSessionId) {
        return this.#roomServicePort.heartbeat(roomCode, playerSessionId);
    }

    getGameHistory(gameId, playerSessionId) {
        return this.#roomServicePort.getGameHistory(gameId, playerSessionId);
    }

    getLegalMoves(roomCode, playerSessionId, from) {
        return this.#roomServicePort.getLegalMoves(roomCode, playerSessionId, from);
    }

    getGameHistoryByRoom(roomCode) {
        return this.#roomServicePort.getGameHistoryByRoom(roomCode);
    }
}
