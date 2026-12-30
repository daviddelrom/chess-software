import { RoomServicePort } from "../application/RoomServicePort.js";

export class RoomServiceError extends Error {
    constructor(status, code, message) {
        super(message);
        this.name = "RoomServiceError";
        this.status = status;
        this.code = code;
    }
}

export class HttpRoomServiceAdapter extends RoomServicePort {
    #baseUrl;
    #fetch;

    constructor({ baseUrl = "http://localhost:8080", fetchImplementation = globalThis.fetch } = {}) {
        super();
        if (typeof fetchImplementation !== "function") {
            throw new TypeError("fetchImplementation must be a function");
        }
        this.#baseUrl = baseUrl.replace(/\/+$/, "");
        this.#fetch = fetchImplementation;
    }

    createRoom(alias) {
        return this.#request("/api/rooms", { method: "POST", body: { alias } });
    }

    listOpenRooms() {
        return this.#request("/api/rooms");
    }

    joinRoom(roomCode, alias) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/join`, {
            method: "POST",
            body: { alias },
        });
    }

    getRoomState(roomCode, playerSessionId) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}`, { playerSessionId });
    }

    playMove(roomCode, playerSessionId, move) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/moves`, {
            method: "POST",
            playerSessionId,
            body: {
                from: move.from,
                to: move.to,
                promotion: move.promotion ?? null,
            },
        });
    }

    offerDraw(roomCode, playerSessionId) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/draw-offers`, {
            method: "POST",
            playerSessionId,
        });
    }

    respondToDrawOffer(roomCode, playerSessionId, response) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/draw-offers/response`, {
            method: "POST",
            playerSessionId,
            body: { response },
        });
    }

    heartbeat(roomCode, playerSessionId) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/heartbeat`, {
            method: "POST",
            playerSessionId,
        });
    }

    getGameHistory(gameId, playerSessionId) {
        return this.#request(`/api/games/${encodeURIComponent(gameId)}/history`, { playerSessionId });
    }

    getLegalMoves(roomCode, playerSessionId, from) {
        return this.#request(`/api/rooms/${encodeURIComponent(roomCode)}/legal-moves?from=${encodeURIComponent(from)}`, { playerSessionId });
    }

    getGameHistoryByRoom(roomCode) {
        return this.#request(`/api/games/by-room/${encodeURIComponent(roomCode)}/history`);
    }

    async #request(path, { method = "GET", playerSessionId, body } = {}) {
        const headers = {};
        if (body !== undefined) {
            headers["Content-Type"] = "application/json";
        }
        if (playerSessionId !== undefined) {
            headers.Authorization = `Bearer ${playerSessionId}`;
        }

        let response;
        try {
            response = await this.#fetch.call(globalThis, `${this.#baseUrl}${path}`, {
                method,
                headers,
                ...(body === undefined ? {} : { body: JSON.stringify(body) }),
            });
        } catch {
            throw new RoomServiceError(0, "network_error", "No se pudo conectar con el servidor.");
        }

        let result;
        try {
            result = await response.json();
        } catch {
            throw new RoomServiceError(
                response.status,
                "invalid_response",
                "El servidor devolvió una respuesta no válida.",
            );
        }

        if (!response.ok) {
            const code = typeof result?.code === "string" ? result.code : "request_failed";
            const message = typeof result?.message === "string"
                ? result.message
                : "La solicitud no se pudo completar.";
            throw new RoomServiceError(response.status, code, message);
        }
        return result;
    }
}
