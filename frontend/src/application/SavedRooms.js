const KEY = "chess.savedRooms.v1";

export class SavedRoomsError extends Error {
    constructor(code) {
        super(code);
        this.name = "SavedRoomsError";
        this.code = code;
    }
}

export class SavedRooms {
    constructor(storage) {
        this.storage = storage;
    }

    list() {
        let stored;
        try {
            stored = this.storage.getItem(KEY);
        } catch {
            throw new SavedRoomsError("storage_unavailable");
        }
        if (stored === null) return [];
        let rooms;
        try {
            rooms = JSON.parse(stored);
        } catch {
            throw new SavedRoomsError("storage_invalid");
        }
        if (!Array.isArray(rooms) || !rooms.every((room) =>
            room && typeof room.roomCode === "string" && typeof room.gameId === "string"
            && typeof room.playerSessionId === "string" && ["WHITE", "BLACK"].includes(room.side))) {
            throw new SavedRoomsError("storage_invalid");
        }
        return rooms;
    }

    save(room) {
        const rooms = this.list().filter((saved) => saved.gameId !== room.gameId
            || saved.playerSessionId !== room.playerSessionId);
        rooms.unshift({ roomCode: room.roomCode, gameId: room.gameId,
            playerSessionId: room.playerSessionId, side: room.side });
        try {
            this.storage.setItem(KEY, JSON.stringify(rooms));
        } catch {
            throw new SavedRoomsError("storage_unavailable");
        }
    }
}
