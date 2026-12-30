import { RoomServicePort } from "../application/RoomServicePort.js";

const initialPieces = [
    ["a1", "WHITE", "ROOK"], ["b1", "WHITE", "KNIGHT"], ["c1", "WHITE", "BISHOP"],
    ["d1", "WHITE", "QUEEN"], ["e1", "WHITE", "KING"], ["f1", "WHITE", "BISHOP"],
    ["g1", "WHITE", "KNIGHT"], ["h1", "WHITE", "ROOK"],
    ["a2", "WHITE", "PAWN"], ["b2", "WHITE", "PAWN"], ["c2", "WHITE", "PAWN"],
    ["d2", "WHITE", "PAWN"], ["e2", "WHITE", "PAWN"], ["f2", "WHITE", "PAWN"],
    ["g2", "WHITE", "PAWN"], ["h2", "WHITE", "PAWN"],
    ["a8", "BLACK", "ROOK"], ["b8", "BLACK", "KNIGHT"], ["c8", "BLACK", "BISHOP"],
    ["d8", "BLACK", "QUEEN"], ["e8", "BLACK", "KING"], ["f8", "BLACK", "BISHOP"],
    ["g8", "BLACK", "KNIGHT"], ["h8", "BLACK", "ROOK"],
    ["a7", "BLACK", "PAWN"], ["b7", "BLACK", "PAWN"], ["c7", "BLACK", "PAWN"],
    ["d7", "BLACK", "PAWN"], ["e7", "BLACK", "PAWN"], ["f7", "BLACK", "PAWN"],
    ["g7", "BLACK", "PAWN"], ["h7", "BLACK", "PAWN"],
].map(([square, color, type]) => ({ square, color, type }));

export class FakeRoomServiceError extends Error {
    constructor(code, message) {
        super(message);
        this.name = "FakeRoomServiceError";
        this.code = code;
    }
}

export class FakeRoomServicePort extends RoomServicePort {
    #responses;
    #storage;
    #sessionId;
    calls = [];

    constructor(responses = {}) {
        super();
        this.#responses = responses;
        this.#storage = responses.storage ?? null;
        this.#sessionId = responses.sessionId ?? this.#newId("session");
        if (this.#storage !== null
                && (typeof this.#storage.getItem !== "function"
                    || typeof this.#storage.setItem !== "function")) {
            throw new TypeError("storage must provide getItem and setItem");
        }
    }

    createRoom(alias) {
        return this.#run("createRoom", [alias], () => {
            this.#requireAlias(alias);
            var rooms = this.#rooms();
            var roomCode;
            do {
                roomCode = this.#newId("room").replace(/[^A-Z0-9]/gi, "").slice(0, 6).toUpperCase();
            } while (rooms.some((room) => room.roomCode === roomCode));
            const gameId = this.#newId("game");
            rooms.push({
                roomCode,
                gameId,
                status: "WAITING",
                players: [{ alias: alias.trim(), playerSessionId: this.#sessionId, side: "WHITE" }],
                pieces: initialPieces,
                sideToMove: "WHITE",
                moveHistory: [],
                pendingDrawOfferFrom: null,
                result: null,
                resultCause: null,
                createdAt: new Date().toISOString(),
                finishedAt: null,
            });
            this.#saveRooms(rooms);
            return this.#createdResponse(rooms.at(-1), "WHITE");
        });
    }

    listOpenRooms() {
        return this.#run("listOpenRooms", [], () => this.#rooms()
            .filter((room) => room.status === "WAITING")
            .map((room) => ({
                roomCode: room.roomCode,
                hostAlias: room.players[0].alias,
                openSeats: 1,
            })));
    }

    joinRoom(roomCode, alias) {
        return this.#run("joinRoom", [roomCode, alias], () => {
            this.#requireAlias(alias);
            const rooms = this.#rooms();
            const room = this.#requireRoom(rooms, roomCode);
            if (room.status !== "WAITING") {
                throw new FakeRoomServiceError("room_full", "La sala ya no tiene plazas disponibles.");
            }
            const sessionId = this.#newId("session");
            room.players.push({
                alias: alias.trim(),
                playerSessionId: sessionId,
                side: "BLACK",
            });
            room.status = "PLAYING";
            this.#saveRooms(rooms);
            return this.#createdResponse(room, "BLACK", sessionId);
        });
    }

    getRoomState(roomCode, playerSessionId) {
        return this.#run("getRoomState", [roomCode, playerSessionId], () => {
            const room = this.#authorizedRoom(roomCode, playerSessionId);
            return this.#roomState(room, playerSessionId);
        });
    }

    playMove(roomCode, playerSessionId, move) {
        return this.#run("playMove", [roomCode, playerSessionId, move], () => {
            const rooms = this.#rooms();
            const room = this.#authorizedRoom(roomCode, playerSessionId, rooms);
            const player = room.players.find((item) => item.playerSessionId === playerSessionId);
            if (room.status !== "PLAYING") {
                throw new FakeRoomServiceError("game_not_started", "La partida todavía no ha comenzado.");
            }
            if (player.side !== room.sideToMove) {
                throw new FakeRoomServiceError("not_your_turn", "No es el turno de este jugador.");
            }
            const piece = room.pieces.find((item) => item.square === move.from);
            if (!piece || piece.color !== player.side) {
                throw new FakeRoomServiceError("invalid_move", "Elige una pieza de tu color.");
            }
            room.pieces = room.pieces
                .filter((item) => item.square !== move.from && item.square !== move.to)
                .concat({ ...piece, square: move.to });
            room.moveHistory.push({
                ply: room.moveHistory.length + 1,
                from: move.from,
                to: move.to,
                promotion: move.promotion ?? null,
            });
            room.sideToMove = room.sideToMove === "WHITE" ? "BLACK" : "WHITE";
            this.#saveRooms(rooms);
            return this.#roomState(room, playerSessionId);
        });
    }

    offerDraw(roomCode, playerSessionId) {
        return this.#run("offerDraw", [roomCode, playerSessionId], () => {
            const rooms = this.#rooms();
            const room = this.#authorizedRoom(roomCode, playerSessionId, rooms);
            const player = room.players.find((item) => item.playerSessionId === playerSessionId);
            if (room.status !== "PLAYING") {
                throw new FakeRoomServiceError("game_not_started", "La partida todavía no ha comenzado.");
            }
            if (room.pendingDrawOfferFrom) {
                throw new FakeRoomServiceError("draw_offer_already_pending", "Ya hay una oferta de tablas.");
            }
            room.pendingDrawOfferFrom = player.side;
            this.#saveRooms(rooms);
            return this.#roomState(room, playerSessionId);
        });
    }

    respondToDrawOffer(roomCode, playerSessionId, response) {
        return this.#run("respondToDrawOffer", [roomCode, playerSessionId, response], () => {
            const rooms = this.#rooms();
            const room = this.#authorizedRoom(roomCode, playerSessionId, rooms);
            const player = room.players.find((item) => item.playerSessionId === playerSessionId);
            if (!room.pendingDrawOfferFrom) {
                throw new FakeRoomServiceError("no_pending_draw_offer", "No hay una oferta de tablas pendiente.");
            }
            if (room.pendingDrawOfferFrom === player.side) {
                throw new FakeRoomServiceError("not_draw_offer_recipient", "No puedes responder a tu propia oferta.");
            }
            if (response === "ACCEPT") {
                room.status = "FINISHED";
                room.result = "DRAW";
                room.resultCause = "AGREEMENT";
                room.finishedAt = new Date().toISOString();
            }
            room.pendingDrawOfferFrom = null;
            this.#saveRooms(rooms);
            return this.#roomState(room, playerSessionId);
        });
    }

    heartbeat(roomCode, playerSessionId) {
        return this.#run("heartbeat", [roomCode, playerSessionId], () => {
            const room = this.#authorizedRoom(roomCode, playerSessionId);
            const opponent = room.players.find((player) => player.playerSessionId !== playerSessionId);
            return { opponentPresence: opponent ? "ONLINE" : null };
        });
    }

    getGameHistory(gameId, playerSessionId) {
        return this.#run("getGameHistory", [gameId, playerSessionId], () => {
            const room = this.#rooms().find((item) => item.gameId === gameId);
            if (!room) {
                throw new FakeRoomServiceError("game_not_found", "No se encontró la partida.");
            }

            this.#authorize(room, playerSessionId);
            return {
                gameId: room.gameId,
                players: room.players.map(({ alias, side }) => ({ alias, side })),
                orderedMoves: room.moveHistory.map(({ ply, from, to, promotion }) => ({
                    ply,
                    from,
                    to,
                    promotion,
                })),
                status: room.status,
                result: room.result,
                resultCause: room.resultCause,
                timestamps: {
                    createdAt: room.createdAt,
                    finishedAt: room.finishedAt,
                },
            };
        });
    }

    getLegalMoves(roomCode, playerSessionId, from) {
        if (this.#storage === null && !Object.hasOwn(this.#responses, "getLegalMoves")) {
            this.calls.push({ operation: "getLegalMoves", arguments: [roomCode, playerSessionId, from] });
            throw new FakeRoomServiceError("legal_moves_unsupported", "La demostración no calcula movimientos legales.");
        }
        return this.#run("getLegalMoves", [roomCode, playerSessionId, from], () => {
            this.#authorizedRoom(roomCode, playerSessionId);
            throw new FakeRoomServiceError("legal_moves_unsupported", "La demostración no calcula movimientos legales.");
        });
    }

    getGameHistoryByRoom(roomCode) {
        return this.#run("getGameHistoryByRoom", [roomCode], () => {
            const room = this.#requireRoom(this.#rooms(), roomCode);
            if (room.status !== "FINISHED") {
                throw new FakeRoomServiceError("game_not_finished", "La partida todavía no ha terminado.");
            }
            return this.getGameHistory(room.gameId, room.players[0].playerSessionId);
        });
    }

    #run(operation, arguments_, fakeOperation) {
        this.calls.push({ operation, arguments: arguments_ });
        return this.#storage === null
            ? this.#responses[operation] ?? null
            : fakeOperation();
    }

    #rooms() {
        const storedRooms = this.#storage.getItem("chess.fake.rooms");
        return storedRooms === null ? [] : JSON.parse(storedRooms);
    }

    #saveRooms(rooms) {
        this.#storage.setItem("chess.fake.rooms", JSON.stringify(rooms));
    }

    #authorizedRoom(roomCode, playerSessionId, rooms = this.#rooms()) {
        const room = this.#requireRoom(rooms, roomCode);
        this.#authorize(room, playerSessionId);
        return room;
    }

    #requireRoom(rooms, roomCode) {
        const room = rooms.find((item) => item.roomCode === roomCode);
        if (!room) {
            throw new FakeRoomServiceError("room_not_found", "No se encontró la sala.");
        }
        return room;
    }

    #authorize(room, playerSessionId) {
        if (!room.players.some((player) => player.playerSessionId === playerSessionId)) {
            throw new FakeRoomServiceError("invalid_session", "La sesión no pertenece a esta sala.");
        }
    }

    #requireAlias(alias) {
        if (typeof alias !== "string" || alias.trim().length === 0) {
            throw new FakeRoomServiceError("alias_required", "Escribe un alias para continuar.");
        }
        if ([...alias.trim()].length > 32) {
            throw new FakeRoomServiceError("alias_too_long", "El alias no puede superar 32 caracteres.");
        }
    }

    #roomState(room, playerSessionId) {
        const opponent = room.players.find((player) => player.playerSessionId !== playerSessionId);
        return {
            roomCode: room.roomCode,
            gameId: room.gameId,
            status: room.status,
            position: {
                pieces: room.pieces,
                sideToMove: room.sideToMove,
                castlingRights: ["WHITE_KINGSIDE", "WHITE_QUEENSIDE", "BLACK_KINGSIDE", "BLACK_QUEENSIDE"],
                enPassantTarget: null,
                halfmoveClock: room.moveHistory.length,
            },
            sideToMove: room.sideToMove,
            recentMoves: room.moveHistory,
            players: room.players,
            result: room.result,
            resultCause: room.resultCause,
            pendingDrawOfferFrom: room.pendingDrawOfferFrom,
            opponentPresence: opponent ? "ONLINE" : null,
        };
    }

    #createdResponse(room, side, playerSessionId = this.#sessionId) {
        return {
            roomCode: room.roomCode,
            gameId: room.gameId,
            playerSessionId,
            assignedSide: side,
        };
    }

    #newId(prefix) {
        const randomPart = globalThis.crypto?.randomUUID?.().replaceAll("-", "")
            ?? Math.random().toString(36).slice(2);
        return `${prefix}-${randomPart}`;
    }
}
