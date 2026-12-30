import { RoomPoller } from "./RoomPoller.js";
import { SavedRooms } from "./SavedRooms.js";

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
    invalid_move: "El movimiento no es válido.",
    draw_offer_already_pending: "Ya hay una oferta de tablas pendiente.",
    no_pending_draw_offer: "No hay una oferta de tablas pendiente.",
    not_draw_offer_recipient: "Solo quien recibe la oferta puede responder.",
    game_not_started: "La partida todavía no ha comenzado.",
    game_finished: "La partida ha terminado.",
    game_not_found: "No se encontró el histórico de esta partida.",
    game_not_finished: "La partida todavía no ha terminado.",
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
    #savedRooms;
    #state = null;
    #legalMoves = [];
    #selectionVersion = 0;
    #screenVersion = 0;
    #stateVersion = 0;
    #historyVersion = 0;
    #promotionTarget = null;
    #pendingActions = new Set();

    constructor(root, roomUseCases) {
        if (!(root instanceof HTMLElement)) {
            throw new TypeError("root must be an HTMLElement");
        }
        if (roomUseCases === null || typeof roomUseCases.createRoom !== "function") {
            throw new TypeError("roomUseCases must provide room operations");
        }
        this.#root = root;
        this.#roomUseCases = roomUseCases;
        let storage;
        try {
            storage = root.ownerDocument.defaultView.localStorage;
        } catch {
            storage = null;
        }
        this.#savedRooms = new SavedRooms(storage);
        this.#bindEvents();
    }

    async start() {
        this.#root.ownerDocument.defaultView.addEventListener("pagehide", () => this.stop(), { once: true });
        this.#renderSavedRooms();
    }

    stop() {
        this.#poller?.stop();
    }

    async refreshRooms() {
        const version = this.#screenVersion;
        try {
            const rooms = await this.#roomUseCases.listOpenRooms();
            if (version !== this.#screenVersion) return;
            this.#rooms = rooms;
            this.#renderRooms();
            this.#clearError();
        } catch (error) {
            if (version === this.#screenVersion) this.#showError(error);
        }
    }

    async #createRoom(event) {
        event.preventDefault();
        const alias = this.#root.querySelector("#player-alias").value;
        const version = this.#screenVersion;
        try {
            const created = await this.#roomUseCases.createRoom(alias);
            this.#saveCreatedRoom(created);
            if (version === this.#screenVersion) await this.#enterRoom(created);
        } catch (error) {
            if (version === this.#screenVersion) this.#showError(error);
        }
    }

    async #joinListedRoom(roomCode) {
        const room = this.#rooms.find((candidate) => candidate.roomCode === roomCode);
        if (!room) {
            this.#showError({ code: "room_not_found" });
            return;
        }
        await this.#joinRoom(room.roomCode);
    }

    async #joinRoomByCode(event) {
        event.preventDefault();
        const roomCode = this.#root.querySelector("#join-room-code").value.trim().toUpperCase();
        await this.#joinRoom(roomCode);
    }

    async #joinRoom(roomCode) {
        const alias = this.#root.querySelector("#player-alias").value;
        const version = this.#screenVersion;
        try {
            const joined = await this.#roomUseCases.joinRoom(roomCode, alias);
            this.#saveCreatedRoom(joined);
            if (version === this.#screenVersion) await this.#enterRoom(joined);
        } catch (error) {
            if (version === this.#screenVersion) this.#showError(error);
        }
    }

    #saveCreatedRoom(created) {
        try {
            this.#savedRooms.save({ ...created, side: created.assignedSide });
            this.#renderSavedRooms();
        } catch (error) {
            this.#showStorageWarning(error);
        }
    }

    async #enterRoom(created) {
        this.stop();
        ++this.#screenVersion;
        this.#currentRoom = { roomCode: created.roomCode, gameId: created.gameId,
            playerSessionId: created.playerSessionId, side: created.assignedSide ?? created.side };
        this.#state = null;
        this.#clearSelection();
        this.#root.querySelector("#chessboard").replaceChildren();
        this.#root.querySelector("#turn-status").textContent = "Cargando partida…";
        this.#root.querySelector("#turn-hint").textContent = "Cargando partida…";
        this.#root.querySelector("#room-status").textContent = "Cargando";
        this.#root.querySelector("#lobby").hidden = true;
        this.#root.querySelector("#intro").hidden = true;
        this.#root.querySelector("#history-panel").hidden = true;
        this.#root.querySelector("#room-panel").hidden = false;
        this.#root.querySelector("#room-code").textContent = this.#currentRoom.roomCode;
        this.#root.querySelector("#player-color").textContent =
            this.#currentRoom.side === "WHITE" ? "Blancas" : "Negras";
        const room = this.#currentRoom;
        await this.#performRoomAction(() => this.#roomUseCases.getRoomState(room.roomCode, room.playerSessionId));
        if (this.#currentRoom === room && this.#state?.status !== "FINISHED") this.#startPolling();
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

    async #playMove(from, to, promotion = null) {
        this.#clearSelection();
        await this.#performRoomAction(() => this.#roomUseCases.playMove(
            this.#currentRoom.roomCode,
            this.#currentRoom.playerSessionId,
            { from, to, promotion },
        ));
    }

    async #performRoomAction(action) {
        if (!this.#currentRoom) {
            return;
        }
        const room = this.#currentRoom;
        const version = ++this.#stateVersion;
        const actionToken = { room };
        this.#pendingActions.add(actionToken);
        try {
            const state = await action();
            if (this.#currentRoom !== room || version !== this.#stateVersion) return;
            this.#renderRoom(state);
            if (state.status === "FINISHED") {
                this.stop();
            }
            this.#clearError();
        } catch (error) {
            if (this.#currentRoom === room && version === this.#stateVersion) this.#showError(error);
        } finally {
            this.#pendingActions.delete(actionToken);
        }
    }

    #startPolling() {
        this.#poller?.stop();
        this.#poller = new RoomPoller(async () => {
            const room = this.#currentRoom;
            if (!room || [...this.#pendingActions].some((action) => action.room === room)) {
                return;
            }
            const version = this.#stateVersion;
            try {
                await this.#roomUseCases.heartbeat(room.roomCode, room.playerSessionId);
                const state = await this.#roomUseCases.getRoomState(room.roomCode, room.playerSessionId);
                if (this.#currentRoom !== room || version !== this.#stateVersion) return;
                this.#renderRoom(state);
                if (state.status === "FINISHED") this.stop();
            } catch (error) {
                if (this.#currentRoom === room && version === this.#stateVersion) this.#showError(error);
            }
        }, { intervalMs: 1000 });
        this.#poller.start();
    }

    #bindEvents() {
        this.#root.querySelector("#nickname-form").addEventListener("submit", (event) => {
            event.preventDefault();
            const alias = this.#root.querySelector("#player-alias").value.trim();
            if (!alias) return this.#showError({ code: "alias_required" });
            if ([...alias].length > 32) return this.#showError({ code: "alias_too_long" });
            this.#root.querySelector("#nickname-panel").hidden = true;
            this.#root.querySelector("#lobby").hidden = false;
            this.#clearError();
            void this.refreshRooms();
        });
        this.#root.querySelector("#return-lobby").addEventListener("click", () => this.#returnToLobby());
        this.#root.querySelector("#saved-rooms").addEventListener("click", (event) => {
            const button = event.target.closest("[data-saved-index]");
            if (!button) return;
            const rooms = this.#readSavedRooms();
            if (!rooms) return;
            const room = rooms[Number(button.dataset.savedIndex)];
            if (room && button.dataset.action === "open") void this.#enterRoom(room);
            if (room && button.dataset.action === "history") void this.#showHistoryByRoom(room.roomCode);
        });
        this.#root.querySelector("#history-code-form").addEventListener("submit", (event) => {
            event.preventDefault();
            void this.#showHistoryByRoom(this.#root.querySelector("#history-room-code").value.trim().toUpperCase());
        });
        this.#root.querySelector("#promotion-choice").addEventListener("click", (event) => {
            const button = event.target.closest("[data-promotion]");
            if (!button || !this.#promotionTarget) return;
            const move = this.#promotionTarget.find((candidate) => candidate.promotion === button.dataset.promotion);
            if (move) void this.#playMove(move.from, move.to, move.promotion);
        });
        this.#root.querySelector("#cancel-promotion").addEventListener("click", () => {
            this.#promotionTarget = null;
            this.#root.querySelector("#promotion-choice").hidden = true;
        });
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

    #returnToLobby() {
        this.stop();
        ++this.#screenVersion;
        ++this.#stateVersion;
        ++this.#historyVersion;
        this.#currentRoom = null;
        this.#state = null;
        this.#clearSelection();
        this.#root.querySelector("#room-panel").hidden = true;
        this.#root.querySelector("#history-panel").hidden = true;
        this.#root.querySelector("#intro").hidden = false;
        this.#root.querySelector("#lobby").hidden = false;
        this.#clearError();
        this.#renderSavedRooms();
        void this.refreshRooms();
    }

    #showStorageWarning(error) {
        const warning = this.#root.querySelector("#storage-warning");
        warning.textContent = error?.code === "storage_invalid"
            ? "Los datos de salas guardadas no son válidos. No se modificarán; no se pueden consultar ni guardar salas en este navegador."
            : "No se puede acceder al almacenamiento de salas de este navegador. Anota el código para consultar el histórico.";
        warning.hidden = false;
    }

    #readSavedRooms() {
        try {
            return this.#savedRooms.list();
        } catch (error) {
            this.#showStorageWarning(error);
            return null;
        }
    }

    #renderSavedRooms() {
        const list = this.#root.querySelector("#saved-rooms");
        list.replaceChildren();
        const rooms = this.#readSavedRooms();
        if (!rooms) {
            const item = document.createElement("li");
            item.className = "empty-state";
            item.textContent = "No se pueden cargar las salas guardadas.";
            list.append(item);
            return;
        }
        if (!rooms.length) {
            const item = document.createElement("li");
            item.className = "empty-state";
            item.textContent = "Todavía no hay salas guardadas.";
            list.append(item);
        }
        rooms.forEach((room, index) => {
            const item = document.createElement("li");
            item.className = "room-card";
            const label = document.createElement("strong");
            label.textContent = `${room.roomCode} · ${room.side === "WHITE" ? "blancas" : "negras"}`;
            item.append(label);
            for (const [action, text] of [["open", "Abrir sala"], ["history", "Ver histórico"]]) {
                const button = document.createElement("button");
                button.type = "button";
                button.className = "button button-secondary";
                button.dataset.savedIndex = index;
                button.dataset.action = action;
                button.textContent = text;
                item.append(button);
            }
            list.append(item);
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
        if (this.#state && JSON.stringify([this.#state.status, this.#state.sideToMove, this.#state.position])
                !== JSON.stringify([state.status, state.sideToMove, state.position])) {
            this.#clearSelection();
        }
        this.#state = state;
        this.#root.querySelector("#view-game-history").hidden = state.status !== "FINISHED";
        this.#root.querySelector("#room-status").textContent = this.#statusText(state.status);
        const canPlay = state.status === "PLAYING" && state.sideToMove === this.#currentRoom.side;
        this.#root.querySelector("#turn-status").textContent = state.status === "PLAYING"
            ? `${canPlay ? "Tu turno" : "Turno del rival"} · ${state.sideToMove === "WHITE" ? "blancas" : "negras"}`
            : state.status === "FINISHED" ? "Partida finalizada" : "Esperando rival";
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
        this.#root.querySelector("#turn-hint").textContent = canPlay
            ? "Selecciona una pieza y después su casilla de destino."
            : state.status === "FINISHED"
                ? `Partida terminada${state.resultCause === "AGREEMENT" ? " por acuerdo de tablas" : ""}.`
                : state.status === "PLAYING" ? "Espera el movimiento de tu rival." : "Espera a que comience la partida.";
    }

    async #showGameHistory() {
        const room = this.#currentRoom;
        if (!room) {
            return;
        }
        const version = ++this.#historyVersion;
        try {
            const history = await this.#roomUseCases.getGameHistory(
                room.gameId,
                room.playerSessionId,
            );
            if (this.#currentRoom !== room || version !== this.#historyVersion) {
                return;
            }
            this.#renderGameHistory(history);
            this.#root.querySelector("#history-panel").hidden = false;
            this.#clearError();
        } catch (error) {
            if (this.#currentRoom === room && version === this.#historyVersion) this.#showError(error);
        }
    }

    async #showHistoryByRoom(roomCode) {
        const screen = this.#screenVersion;
        const version = ++this.#historyVersion;
        this.#root.querySelector("#history-panel").hidden = true;
        try {
            const history = await this.#roomUseCases.getGameHistoryByRoom(roomCode);
            if (screen !== this.#screenVersion || version !== this.#historyVersion) return;
            this.#renderGameHistory(history);
            this.#root.querySelector("#history-panel").hidden = false;
            this.#clearError();
        } catch (error) {
            if (screen === this.#screenVersion && version === this.#historyVersion) this.#showError(error);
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
        const black = this.#currentRoom.side === "BLACK";
        for (let row = 0; row < 8; row++) {
            const rank = black ? row + 1 : 8 - row;
            for (let column = 0; column < 8; column++) {
                const fileIndex = black ? 7 - column : column;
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
                if (this.#legalMoves.some((move) => move.to === coordinate)) {
                    button.classList.add("square-legal");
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

    #clearSelection() {
        ++this.#selectionVersion;
        this.#selectedSquare = null;
        this.#legalMoves = [];
        this.#promotionTarget = null;
        this.#root.querySelector("#promotion-choice").hidden = true;
    }

    async #selectOrMove(coordinate) {
        const room = this.#currentRoom;
        const state = this.#state;
        if (!room || state?.status !== "PLAYING" || state.sideToMove !== room.side) return;
        if (this.#promotionTarget) return;
        if (coordinate === this.#selectedSquare) {
            this.#clearSelection();
            this.#renderBoard(state.position);
            return;
        }
        const moves = this.#legalMoves.filter((move) => move.to === coordinate);
        if (moves.length) {
            if (moves.some((move) => move.promotion !== null)) {
                this.#promotionTarget = moves;
                const choice = this.#root.querySelector("#promotion-choice");
                choice.querySelectorAll("[data-promotion]").forEach((button) => {
                    button.hidden = !moves.some((move) => move.promotion === button.dataset.promotion);
                });
                choice.hidden = false;
            } else {
                void this.#playMove(moves[0].from, moves[0].to);
            }
            return;
        }
        const piece = state.position.pieces.find((item) => item.square === coordinate);
        this.#clearSelection();
        if (!piece || piece.color !== room.side) {
            this.#renderBoard(state.position);
            return;
        }
        this.#selectedSquare = coordinate;
        const version = this.#selectionVersion;
        this.#renderBoard(state.position);
        try {
            const result = await this.#roomUseCases.getLegalMoves(room.roomCode, room.playerSessionId, coordinate);
            if (this.#currentRoom !== room || version !== this.#selectionVersion) return;
            if (!Array.isArray(result?.moves)) throw new Error("No se pudieron consultar los movimientos legales.");
            this.#legalMoves = result.moves.filter((move) => move.from === coordinate);
            this.#renderBoard(this.#state.position);
            this.#clearError();
        } catch (error) {
            if (this.#currentRoom !== room || version !== this.#selectionVersion) return;
            this.#clearSelection();
            this.#renderBoard(this.#state.position);
            this.#showError(error);
        }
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
