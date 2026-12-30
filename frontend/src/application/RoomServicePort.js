export class RoomServicePort {
    async createRoom() {
        throw new Error("createRoom must be implemented");
    }

    async listOpenRooms() {
        throw new Error("listOpenRooms must be implemented");
    }

    async joinRoom() {
        throw new Error("joinRoom must be implemented");
    }

    async getRoomState() {
        throw new Error("getRoomState must be implemented");
    }

    async playMove() {
        throw new Error("playMove must be implemented");
    }

    async offerDraw() {
        throw new Error("offerDraw must be implemented");
    }

    async respondToDrawOffer() {
        throw new Error("respondToDrawOffer must be implemented");
    }

    async heartbeat() {
        throw new Error("heartbeat must be implemented");
    }

    async getGameHistory() {
        throw new Error("getGameHistory must be implemented");
    }

    async getLegalMoves() {
        throw new Error("getLegalMoves must be implemented");
    }

    async getGameHistoryByRoom() {
        throw new Error("getGameHistoryByRoom must be implemented");
    }
}
