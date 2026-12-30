import { RoomPoller } from "./RoomPoller.js";

const PIECE_SYMBOLS = {
    WHITE: { KING: "♔", QUEEN: "♕", ROOK: "♖", BISHOP: "♗", KNIGHT: "♘", PAWN: "♙" },
    BLACK: { KING: "♚", QUEEN: "♛", ROOK: "♜", BISHOP: "♝", KNIGHT: "♞", PAWN: "♟" },
};

const ERROR_MESSAGES = {
    alias_required: "Escribe un alias para continuar.",
    alias_too_long: "El alias no puede superar 32 caracteres.",
    room_not_found: "La sala ya no está disponible. Actualiza la lista.",
    room_full: "La sala ya está llena.",
    invalid_room_code: "El código de sala no es válido.",
    invalid_session: "No se pudo recuperar esta sesión.",
    not_your_turn: "Espera tu turno para mover.",
    invalid_move: "El movimiento no es válido en esta demostración.",
    draw_offer_already_pending: "Ya hay una oferta de tablas pendiente.",
    no_pending_draw_offer: "No hay una oferta de tablas pendiente.",
    not_draw_offer_recipient: "Solo quien recibe la oferta puede responder.",
    game_not_started: "La partida todavía no ha comenzado.",
    game_finished: "La partida ha terminado.",
    game_not_found: "No se encontró el histórico de esta partida.",
    network_error: "No se pudo conectar con el servidor.",
};

const RESULT_LABELS = {
    WHITE_WINS: "Victoria de las blancas",
    BLACK_WINS: "Victoria de las negras",
    DRAW: "Tablas",
};

const CAUSE_LABELS = {
    CHECKMATE: "jaque mate",
    STALEMATE: "ahogado",
    DEAD_POSITION: "posición muerta",
    FIVEFOLD_REPETITION: "quinta repetición",
    SEVENTY_FIVE_MOVE_RULE: "regla de los 75 movimientos",
    AGREEMENT: "acuerdo",
};

export class RoomPage {
    #root;
    #roomUseCases;
    #currentRoom = null;
    #selectedSquare = null;
    #rooms = [];
    #poller = null;

    constructor(root, roomUseCases) {
        if (!(root instanceof HTMLElement)) {
            throw new TypeError("root must be an HTMLElement");
        }
        if (roomUseCases === null || typeof roomUseCases.createRoom !== "function") {
            throw new TypeError("roomUseCases must provide room operations");
        }
        this.#root = root;
        this.#roomUseCases = roomUseCases;
        this.#bindEvents();
    }

    async start() {
        this.#root.ownerDocument.defaultView.addEventListener("pagehide", () => this.stop(), { once: true });
        await this.refreshRooms();
    }

    stop() {
        this.#poller?.stop();
    }

    async refreshRooms() {
        try {
            this.#rooms = await this.#roomUseCases.listOpenRooms();
            this.#renderRooms();
            this.#clearError();
        } catch (error) {
            this.#showError(error);
        }
    }

    async #createRoom(event) {
        event.preventDefault();
        const alias = this.#root.querySelector("#player-alias").value;
        try {
            const created = await this.#roomUseCases.createRoom(alias);
            this.#poller?.stop();
            this.#currentRoom = {
                roomCode: created.roomCode,
                gameId: created.gameId,
                playerSessionId: created.playerSessionId,
                side: created.assignedSide,
            };
            await this.#loadRoomState();
            this.#clearError();
            this.#startPolling();
            await this.refreshRooms();
        } catch (error) {
            this.#showError(error);
        }
    }

    async #joinListedRoom(roomCode) {
        const room = this.#rooms.find((candidate) => candidate.roomCode === roomCode);
        if (!room) {
            this.#showError({ code: "room_not_found" });
            return;
        }
        const alias = this.#root.querySelector("#player-alias").value;
        try {
            const joined = await this.#roomUseCases.joinRoom(room.roomCode, alias);
            this.#poller?.stop();
            this.#currentRoom = {
                roomCode: joined.roomCode,
                gameId: joined.gameId,
                playerSessionId: joined.playerSessionId,
                side: joined.assignedSide,
            };
            await this.#loadRoomState();
            this.#clearError();
            this.#startPolling();
            await this.refreshRooms();
        } catch (error) {
            this.#showError(error);
        }
    }

    async #joinRoomByCode(event) {
        event.preventDefault();
        const roomCode = this.#root.querySelector("#join-room-code").value.trim().toUpperCase();
        const alias = this.#root.querySelector("#player-alias").value;
        try {
            const joined = await this.#roomUseCases.joinRoom(roomCode, alias);
            this.#poller?.stop();
            this.#currentRoom = {
                roomCode: joined.roomCode,
                gameId: joined.gameId,
                playerSessionId: joined.playerSessionId,
                side: joined.assignedSide,
            };
            await this.#loadRoomState();
            this.#clearError();
            this.#startPolling();
            await this.refreshRooms();
        } catch (error) {
            this.#showError(error);
        }
    }

    async #loadRoomState() {
        if (!this.#currentRoom) {
            return;
        }
        this.#root.querySelector("#history-panel").hidden = true;
        const state = await this.#roomUseCases.getRoomState(
            this.#currentRoom.roomCode,
            this.#currentRoom.playerSessionId,
        );
        this.#renderRoom(state);
        this.#root.querySelector("#room-panel").hidden = false;
        this.#root.querySelector("#room-code").textContent = this.#currentRoom.roomCode;
        this.#root.querySelector("#player-color").textContent =
            this.#currentRoom.side === "WHITE" ? "Blancas" : "Negras";
    }

    async #offerDraw() {
        await this.#performRoomAction(() => this.#roomUseCases.offerDraw(
            this.#currentRoom.roomCode,
            this.#currentRoom.playerSessionId,
        ));
    }

    async #respondToDrawOffer(response) {
        await this.#performRoomAction(() => this.#roomUseCases.respondToDrawOffer(
            this.#currentRoom.roomCode,
            this.#currentRoom.playerSessionId,
            response,
        ));
    }

    async #playMove(from, to) {
        this.#selectedSquare = null;
        this.#root.querySelectorAll(".square-selected").forEach(
            (square) => square.classList.remove("square-selected"),
        );
        await this.#performRoomAction(() => this.#roomUseCases.playMove(
            this.#currentRoom.roomCode,
            this.#currentRoom.playerSessionId,
            { from, to, promotion: null },
        ));
    }

    async #performRoomAction(action) {
        if (!this.#currentRoom) {
            return;
        }
        try {
            const state = await action();
            this.#renderRoom(state);
            if (state.status === "FINISHED") {
                this.stop();
            }
            this.#clearError();
        } catch (error) {
            this.#showError(error);
        }
    }

    #startPolling() {
        this.#poller?.stop();
        this.#poller = new RoomPoller(async () => {
            const room = this.#currentRoom;
            if (!room) {
                return;
            }
            await this.#roomUseCases.heartbeat(room.roomCode, room.playerSessionId);
            const state = await this.#roomUseCases.getRoomState(room.roomCode, room.playerSessionId);
            if (this.#currentRoom !== room) {
                return;
            }
            this.#renderRoom(state);
            this.#clearError();
            if (state.status === "FINISHED") {
                this.stop();
            }
        }, {
            intervalMs: 1000,
            onError: (error) => this.#showError(error),
        });
        this.#poller.start();
    }

    #bindEvents() {
        this.#root.querySelector("#create-room-form").addEventListener(
            "submit",
            (event) => this.#createRoom(event),
        );
        this.#root.querySelector("#join-room-form").addEventListener(
            "submit",
            (event) => this.#joinRoomByCode(event),
        );
        this.#root.querySelector("#refresh-rooms").addEventListener(
            "click",
            () => this.refreshRooms(),
        );
        this.#root.querySelector("#refresh-room-state").addEventListener(
            "click",
            () => this.#performRoomAction(() => this.#roomUseCases.getRoomState(
                this.#currentRoom.roomCode,
                this.#currentRoom.playerSessionId,
            )),
        );
        this.#root.querySelector("#room-list").addEventListener("click", (event) => {
            const button = event.target.closest("[data-room-code]");
            if (button) {
                this.#joinListedRoom(button.dataset.roomCode);
            }
        });
        this.#root.querySelector("#offer-draw").addEventListener("click", () => this.#offerDraw());
        this.#root.querySelector("#accept-draw").addEventListener(
            "click",
            () => this.#respondToDrawOffer("ACCEPT"),
        );
        this.#root.querySelector("#reject-draw").addEventListener(
            "click",
            () => this.#respondToDrawOffer("REJECT"),
        );
        this.#root.querySelector("#view-game-history").addEventListener(
            "click",
            () => this.#showGameHistory(),
        );
        this.#root.querySelector("#chessboard").addEventListener("click", (event) => {
            const square = event.target.closest("[data-square]");
            if (square) {
                this.#selectOrMove(square.dataset.square);
            }
        });
    }

    #renderRooms() {
        const roomList = this.#root.querySelector("#room-list");
        roomList.replaceChildren();
        if (this.#rooms.length === 0) {
            const emptyMessage = document.createElement("li");
            emptyMessage.className = "empty-state";
            emptyMessage.textContent = "No hay salas abiertas todavía.";
            roomList.append(emptyMessage);
            return;
        }
        for (const room of this.#rooms) {
            const item = document.createElement("li");
            item.className = "room-card";
            const details = document.createElement("div");
            const host = document.createElement("strong");
            host.textContent = room.hostAlias;
            const code = document.createElement("span");
            code.textContent = room.roomCode;
            details.append(host, code);

            const joinButton = document.createElement("button");
            joinButton.type = "button";
            joinButton.className = "button button-secondary";
            joinButton.dataset.roomCode = room.roomCode;
            joinButton.textContent = "Unirse a esta sala";
            item.append(details, joinButton);
            roomList.append(item);
        }
    }

    #renderRoom(state) {
        this.#root.querySelector("#view-game-history").hidden = state.status !== "FINISHED";
        this.#root.querySelector("#room-status").textContent = this.#statusText(state.status);
        this.#root.querySelector("#turn-status").textContent =
            state.sideToMove === "WHITE" ? "Juegan blancas" : "Juegan negras";
        const opponentPresence = state.opponentPresence === "ONLINE"
            ? "Rival conectado"
            : state.opponentPresence === "DISCONNECTED"
                ? "Rival desconectado"
                : "Esperando al rival";
        this.#root.querySelector("#opponent-presence").textContent = opponentPresence;
        this.#root.querySelector("#move-count").textContent =
            `${state.recentMoves.length} ${state.recentMoves.length === 1 ? "movimiento" : "movimientos"}`;
        this.#renderBoard(state.position);
        this.#renderDrawOffer(state);
        const canPlay = state.status === "PLAYING" && state.sideToMove === this.#currentRoom.side;
        this.#root.querySelector("#turn-hint").textContent = canPlay
            ? "Selecciona una pieza y después su casilla de destino."
            : state.status === "FINISHED"
                ? `Partida terminada${state.resultCause === "AGREEMENT" ? " por acuerdo de tablas" : ""}.`
                : "Espera a que comience la partida.";
    }

    async #showGameHistory() {
        const room = this.#currentRoom;
        if (!room) {
            return;
        }
        try {
            const history = await this.#roomUseCases.getGameHistory(
                room.gameId,
                room.playerSessionId,
            );
            if (this.#currentRoom !== room) {
                return;
            }
            this.#renderGameHistory(history);
            this.#root.querySelector("#history-panel").hidden = false;
            this.#clearError();
        } catch (error) {
            this.#showError(error);
        }
    }

    #renderGameHistory(history) {
        this.#root.querySelector("#history-players").textContent = history.players
            .map((player) => `${player.alias} (${player.side === "WHITE" ? "blancas" : "negras"})`)
            .join(" · ");
        const result = RESULT_LABELS[history.result] ?? "Resultado no disponible";
        const cause = CAUSE_LABELS[history.resultCause];
        this.#root.querySelector("#history-result").textContent =
            cause ? `${result} por ${cause}` : result;
        this.#root.querySelector("#history-created-at").textContent =
            this.#formatTimestamp(history.timestamps.createdAt);
        this.#root.querySelector("#history-finished-at").textContent =
            this.#formatTimestamp(history.timestamps.finishedAt);

        const moves = this.#root.querySelector("#history-moves");
        moves.replaceChildren();
        if (history.orderedMoves.length === 0) {
            const emptyMessage = document.createElement("li");
            emptyMessage.textContent = "La partida terminó sin jugadas.";
            moves.append(emptyMessage);
            return;
        }
        for (const move of history.orderedMoves) {
            const item = document.createElement("li");
            const promotion = move.promotion ? ` = ${move.promotion.toLowerCase()}` : "";
            item.textContent = `${move.ply}. ${move.from}–${move.to}${promotion}`;
            moves.append(item);
        }
    }

    #formatTimestamp(timestamp) {
        if (!timestamp) {
            return "No disponible";
        }
        const date = new Date(timestamp);
        if (Number.isNaN(date.getTime())) {
            return "No disponible";
        }
        return new Intl.DateTimeFormat("es-ES", {
            dateStyle: "medium",
            timeStyle: "short",
        }).format(date);
    }

    #renderBoard(position) {
        const board = this.#root.querySelector("#chessboard");
        board.replaceChildren();
        const piecesBySquare = new Map(position.pieces.map((piece) => [piece.square, piece]));
        for (let rank = 8; rank >= 1; rank--) {
            for (let fileIndex = 0; fileIndex < 8; fileIndex++) {
                const file = String.fromCharCode("a".charCodeAt(0) + fileIndex);
                const coordinate = `${file}${rank}`;
                const piece = piecesBySquare.get(coordinate);
                const button = document.createElement("button");
                button.type = "button";
                button.className = `board-square ${(rank + fileIndex) % 2 === 0 ? "square-light" : "square-dark"}`;
                button.dataset.square = coordinate;
                button.setAttribute("aria-label", piece
                    ? `${coordinate}, ${this.#pieceColor(piece.color)} ${this.#pieceName(piece.type)}`
                    : `${coordinate}, vacía`);
                if (coordinate === this.#selectedSquare) {
                    button.classList.add("square-selected");
                }
                if (piece) {
                    const symbol = document.createElement("span");
                    symbol.className = piece.color === "WHITE" ? "piece-white" : "piece-black";
                    symbol.textContent = PIECE_SYMBOLS[piece.color][piece.type] ?? "";
                    symbol.setAttribute("aria-hidden", "true");
                    button.append(symbol);
                }
                board.append(button);
            }
        }
    }

    #renderDrawOffer(state) {
        const offerButton = this.#root.querySelector("#offer-draw");
        const responseActions = this.#root.querySelector("#draw-response-actions");
        const isPlaying = state.status === "PLAYING";
        const pendingOffer = state.pendingDrawOfferFrom;
        offerButton.hidden = !isPlaying || pendingOffer !== null;
        responseActions.hidden = !isPlaying || pendingOffer === null || pendingOffer === this.#currentRoom.side;
        const offerStatus = this.#root.querySelector("#draw-offer-status");
        offerStatus.textContent = pendingOffer === null
            ? "Sin oferta de tablas pendiente."
            : pendingOffer === this.#currentRoom.side
                ? "Has propuesto tablas; espera la respuesta del rival."
                : "Tu rival propone tablas.";
    }

    #selectOrMove(coordinate) {
        if (!this.#currentRoom || !this.#root.querySelector("#turn-hint").textContent.startsWith("Selecciona")) {
            return;
        }
        if (this.#selectedSquare === null) {
            this.#selectedSquare = coordinate;
            const statePosition = this.#root.querySelector("#chessboard");
            const selectedButton = statePosition.querySelector(`[data-square="${coordinate}"]`);
            if (selectedButton) {
                selectedButton.classList.add("square-selected");
            }
            return;
        }
        const from = this.#selectedSquare;
        if (from === coordinate) {
            this.#selectedSquare = null;
            void this.#performRoomAction(() => this.#roomUseCases.getRoomState(
                this.#currentRoom.roomCode,
                this.#currentRoom.playerSessionId,
            ));
            return;
        }
        void this.#playMove(from, coordinate);
    }

    #statusText(status) {
        return {
            WAITING: "Esperando rival",
            PLAYING: "Partida en curso",
            FINISHED: "Partida finalizada",
        }[status] ?? "Estado no disponible";
    }

    #pieceColor(color) {
        return color === "WHITE" ? "blancas" : "negras";
    }

    #pieceName(type) {
        return {
            KING: "rey",
            QUEEN: "dama",
            ROOK: "torre",
            BISHOP: "alfil",
            KNIGHT: "caballo",
            PAWN: "peón",
        }[type] ?? "pieza";
    }

    #showError(error) {
        const message = ERROR_MESSAGES[error?.code]
            ?? error?.message
            ?? "No se pudo completar la acción. Inténtalo de nuevo.";
        const errorElement = this.#root.querySelector("#error-message");
        errorElement.textContent = message;
        errorElement.hidden = false;
    }

    #clearError() {
        const errorElement = this.#root.querySelector("#error-message");
        errorElement.textContent = "";
        errorElement.hidden = true;
    }
}
