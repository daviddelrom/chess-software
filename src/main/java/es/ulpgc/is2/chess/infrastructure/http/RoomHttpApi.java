package es.ulpgc.is2.chess.infrastructure.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import es.ulpgc.is2.chess.application.CreateRoomResult;
import es.ulpgc.is2.chess.application.DrawOfferAlreadyPending;
import es.ulpgc.is2.chess.application.GameFinished;
import es.ulpgc.is2.chess.application.GameHistory;
import es.ulpgc.is2.chess.application.GameNotFound;
import es.ulpgc.is2.chess.application.GameNotFinished;
import es.ulpgc.is2.chess.application.GameNotStarted;
import es.ulpgc.is2.chess.application.InvalidInput;
import es.ulpgc.is2.chess.application.InvalidInputReason;
import es.ulpgc.is2.chess.application.InvalidMove;
import es.ulpgc.is2.chess.application.InvalidSession;
import es.ulpgc.is2.chess.application.JoinRoomResult;
import es.ulpgc.is2.chess.application.LegalMoves;
import es.ulpgc.is2.chess.application.NoPendingDrawOffer;
import es.ulpgc.is2.chess.application.NotDrawOfferRecipient;
import es.ulpgc.is2.chess.application.NotYourTurn;
import es.ulpgc.is2.chess.application.PresenceUpdated;
import es.ulpgc.is2.chess.application.RoomCreated;
import es.ulpgc.is2.chess.application.RoomFull;
import es.ulpgc.is2.chess.application.RoomJoined;
import es.ulpgc.is2.chess.application.RoomNotFound;
import es.ulpgc.is2.chess.application.RoomOperationResult;
import es.ulpgc.is2.chess.application.RoomService;
import es.ulpgc.is2.chess.application.RoomState;
import es.ulpgc.is2.chess.application.RoomSummary;
import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.CastleSide;
import es.ulpgc.is2.chess.domain.CastlingRight;
import es.ulpgc.is2.chess.domain.DrawResponse;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.Piece;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.PieceType;
import es.ulpgc.is2.chess.domain.RoomStatus;
import es.ulpgc.is2.chess.domain.Square;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class RoomHttpApi {
    private static final Pattern ROOM_CODE_PATTERN = Pattern.compile("[A-Za-z0-9]{6}");
    private static final Pattern GAME_ID_PATTERN = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final Pattern SQUARE_PATTERN = Pattern.compile("[a-h][1-8]", Pattern.CASE_INSENSITIVE);
    private static final String AUTHORIZATION_PREFIX = "Bearer ";
    private static final String FRONTEND_HOST = "localhost:8000";
    private static final String FRONTEND_SCHEME = "http";
    private static final String ERROR_RESPONSE_WRITTEN = "roomHttpApi.errorResponseWritten";
    private static final System.Logger LOGGER = System.getLogger(RoomHttpApi.class.getName());

    private final RoomService roomService;
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    private RoomHttpApi(RoomService roomService) {
        this.roomService = Objects.requireNonNull(roomService, "roomService");
    }

    public static Javalin create(RoomService roomService) {
        var api = new RoomHttpApi(roomService);
        var app = Javalin.create(config -> config.bundledPlugins.enableCors(cors ->
                cors.addRule(rule -> {
                    rule.defaultScheme = FRONTEND_SCHEME;
                    rule.allowHost(FRONTEND_HOST);
                })));
        api.registerRoutes(app);
        api.registerExceptionHandlers(app);
        return app;
    }

    private void registerRoutes(Javalin app) {
        app.get("/api/rooms", this::listOpenRooms);
        app.post("/api/rooms", this::createRoom);
        app.post("/api/rooms/{roomCode}/join", this::joinRoom);
        app.get("/api/rooms/{roomCode}", this::getRoomState);
        app.get("/api/rooms/{roomCode}/legal-moves", this::getLegalMoves);
        app.post("/api/rooms/{roomCode}/moves", this::playMove);
        app.post("/api/rooms/{roomCode}/draw-offers", this::offerDraw);
        app.post("/api/rooms/{roomCode}/draw-offers/response", this::respondToDrawOffer);
        app.post("/api/rooms/{roomCode}/heartbeat", this::heartbeat);
        app.get("/api/games/{gameId}/history", this::getGameHistory);
        app.get("/api/games/by-room/{roomCode}/history", this::getGameHistoryByRoom);
    }

    private void registerExceptionHandlers(Javalin app) {
        app.after(context -> {
            if (context.status() == HttpStatus.NOT_FOUND
                    && !Boolean.TRUE.equals(context.attribute(ERROR_RESPONSE_WRITTEN))) {
                writeError(context, 404, "route_not_found", "No se encontró la ruta solicitada.");
            }
        });
        app.exception(ApiException.class, (exception, context) ->
                writeError(context, exception.statusCode(), exception.code(), exception.getMessage()));
        app.exception(Exception.class, (exception, context) -> {
            LOGGER.log(
                    System.Logger.Level.ERROR,
                    "REST request failed with internal error: {0}",
                    exception.getClass().getSimpleName());
            writeError(context, 500, "internal_error", "Se ha producido un error interno.");
        });
    }

    private void listOpenRooms(Context context) {
        var summaries = roomService.listOpenRooms().stream()
                .map(RoomSummaryResponse::from)
                .toList();
        writeJson(context, 200, summaries);
    }

    private void createRoom(Context context) {
        var request = readBody(context);
        var alias = requiredString(request, "alias", "alias_required", "El alias es obligatorio.");
        var result = roomService.createRoom(alias);
        if (result instanceof RoomCreated created) {
            writeJson(context, 201, created);
        } else if (result instanceof InvalidInput invalidInput) {
            writeInvalidInput(context, invalidInput.reason());
        } else {
            throw new IllegalStateException("Unsupported room creation result");
        }
    }

    private void joinRoom(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var request = readBody(context);
        var alias = requiredString(request, "alias", "alias_required", "El alias es obligatorio.");
        var result = roomService.joinRoom(roomCode, alias);
        if (result instanceof RoomJoined joined) {
            writeJson(context, 200, joined);
        } else if (result instanceof InvalidInput invalidInput) {
            writeInvalidInput(context, invalidInput.reason());
        } else if (result instanceof RoomNotFound) {
            writeError(context, 404, "room_not_found", "No se encontró la sala.");
        } else if (result instanceof RoomFull) {
            writeError(context, 409, "room_full", "La sala ya no tiene plazas disponibles.");
        } else {
            throw new IllegalStateException("Unsupported room join result");
        }
    }

    private void getRoomState(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var result = roomService.getRoomState(roomCode, requireSessionId(context));
        writeOperationResult(context, result);
    }

    private void playMove(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var move = toMove(readBody(context));
        var result = roomService.playMove(roomCode, requireSessionId(context), move);
        writeOperationResult(context, result);
    }

    private void getLegalMoves(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var fromValues = context.queryParams("from");
        if (fromValues.size() != 1) {
            throw badRequest("bad_request", "Se requiere una casilla de origen.");
        }
        var from = parseSquare(fromValues.getFirst());
        var result = roomService.getLegalMoves(roomCode, requireSessionId(context), from);
        if (result instanceof LegalMoves legalMoves) {
            writeJson(context, 200, new LegalMovesResponse(legalMoves.moves().stream()
                    .map(LegalMoveResponse::from)
                    .toList()));
        } else {
            writeOperationResult(context, result);
        }
    }

    private void offerDraw(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        if (!context.body().isBlank()) {
            throw badRequest("bad_request", "Esta operación no admite contenido en el cuerpo.");
        }
        var result = roomService.offerDraw(roomCode, requireSessionId(context));
        writeOperationResult(context, result);
    }

    private void respondToDrawOffer(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var request = readBody(context);
        var response = parseDrawResponse(requiredString(
                request,
                "response",
                "bad_request",
                "La respuesta a la oferta es obligatoria."));
        var result = roomService.respondToDrawOffer(roomCode, requireSessionId(context), response);
        writeOperationResult(context, result);
    }

    private void heartbeat(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        if (!context.body().isBlank()) {
            throw badRequest("bad_request", "Esta operación no admite contenido en el cuerpo.");
        }
        var result = roomService.heartbeat(roomCode, requireSessionId(context));
        writeOperationResult(context, result);
    }

    private void getGameHistory(Context context) {
        var gameId = context.pathParam("gameId");
        if (!GAME_ID_PATTERN.matcher(gameId).matches()) {
            throw badRequest("bad_request", "El identificador de partida no es válido.");
        }
        var result = roomService.getGameHistory(gameId, requireSessionId(context));
        if (result instanceof GameHistory history) {
            writeJson(context, 200, GameHistoryResponse.from(history));
        } else if (result instanceof GameNotFound) {
            writeError(context, 404, "game_not_found", "No se encontró la partida.");
        } else if (result instanceof InvalidSession) {
            writeError(context, 403, "invalid_session", "La sesión no es válida para esta partida.");
        } else {
            throw new IllegalStateException("Unsupported game history result");
        }
    }

    private void getGameHistoryByRoom(Context context) {
        var roomCode = requireValidRoomCode(context.pathParam("roomCode"));
        var result = roomService.getFinishedGameHistoryByRoom(roomCode);
        if (result instanceof GameHistory history) {
            writeJson(context, 200, GameHistoryResponse.from(history));
        } else if (result instanceof GameNotFinished) {
            writeError(context, 409, "game_not_finished", "La partida todavía no ha terminado.");
        } else {
            writeOperationResult(context, result);
        }
    }

    private void writeOperationResult(Context context, RoomOperationResult result) {
        if (result instanceof RoomState roomState) {
            writeJson(context, 200, RoomStateResponse.from(roomState));
        } else if (result instanceof PresenceUpdated presenceUpdated) {
            writeJson(context, 200, PresenceUpdatedResponse.from(presenceUpdated));
        } else if (result instanceof RoomNotFound) {
            writeError(context, 404, "room_not_found", "No se encontró la sala.");
        } else if (result instanceof InvalidSession) {
            writeError(context, 403, "invalid_session", "La sesión no es válida para esta sala.");
        } else if (result instanceof GameNotStarted) {
            writeError(context, 409, "game_not_started", "La partida todavía no ha comenzado.");
        } else if (result instanceof GameFinished) {
            writeError(context, 409, "game_finished", "La partida ya ha terminado.");
        } else if (result instanceof NotYourTurn) {
            writeError(context, 409, "not_your_turn", "No es el turno de este jugador.");
        } else if (result instanceof InvalidMove) {
            writeError(context, 400, "invalid_move", "El movimiento no es legal.");
        } else if (result instanceof DrawOfferAlreadyPending) {
            writeError(context, 409, "draw_offer_already_pending", "Ya hay una oferta de tablas pendiente.");
        } else if (result instanceof NoPendingDrawOffer) {
            writeError(context, 409, "no_pending_draw_offer", "No hay ninguna oferta de tablas pendiente.");
        } else if (result instanceof NotDrawOfferRecipient) {
            writeError(context, 409, "not_draw_offer_recipient", "Solo el destinatario puede responder a la oferta.");
        } else {
            throw new IllegalStateException("Unsupported room operation result");
        }
    }

    private void writeInvalidInput(Context context, InvalidInputReason reason) {
        switch (reason) {
            case ALIAS_REQUIRED ->
                writeError(context, 400, "alias_required", "El alias es obligatorio.");
            case ALIAS_TOO_LONG ->
                writeError(context, 400, "alias_too_long", "El alias no puede superar 32 caracteres.");
            case ROOM_CODE_REQUIRED ->
                writeError(context, 400, "room_code_required", "El código de sala es obligatorio.");
            case ROOM_CODE_INVALID ->
                writeError(context, 400, "room_code_invalid", "El código de sala no tiene un formato válido.");
        }
    }

    private JsonObject readBody(Context context) {
        var json = context.body();
        if (json.isBlank()) {
            throw badRequest("bad_request", "El cuerpo JSON es obligatorio.");
        }
        try {
            var request = JsonParser.parseString(json);
            if (!request.isJsonObject()) {
                throw badRequest("bad_request", "El cuerpo de la solicitud debe ser un objeto JSON.");
            }
            return request.getAsJsonObject();
        } catch (JsonParseException exception) {
            throw badRequest("bad_request", "El cuerpo JSON no tiene un formato válido.");
        }
    }

    private String requiredString(JsonObject body, String field, String code, String message) {
        if (!body.has(field) || body.get(field).isJsonNull()) {
            throw badRequest(code, message);
        }
        var value = body.get(field);
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw badRequest("bad_request", "El campo " + field + " debe ser texto.");
        }
        return value.getAsString();
    }

    private String requireValidRoomCode(String roomCode) {
        if (roomCode == null || !ROOM_CODE_PATTERN.matcher(roomCode).matches()) {
            throw badRequest("room_code_invalid", "El código de sala no tiene un formato válido.");
        }
        return roomCode.toUpperCase(Locale.ROOT);
    }

    private String requireSessionId(Context context) {
        var authorization = context.header("Authorization");
        if (authorization == null
                || !authorization.regionMatches(true, 0, AUTHORIZATION_PREFIX, 0, AUTHORIZATION_PREFIX.length())) {
            throw new ApiException(403, "invalid_session", "La sesión no es válida para esta sala.");
        }
        var sessionId = authorization.substring(AUTHORIZATION_PREFIX.length()).trim();
        if (sessionId.isEmpty()) {
            throw new ApiException(403, "invalid_session", "La sesión no es válida para esta sala.");
        }
        return sessionId;
    }

    private Move toMove(JsonObject request) {
        var from = parseSquare(requiredString(
                request,
                "from",
                "bad_request",
                "La casilla de origen es obligatoria."));
        var to = parseSquare(requiredString(
                request,
                "to",
                "bad_request",
                "La casilla de destino es obligatoria."));
        Optional<PieceType> promotion;
        if (!request.has("promotion")) {
            throw badRequest("bad_request", "El campo promotion es obligatorio.");
        }
        var promotionValue = request.get("promotion");
        if (promotionValue instanceof JsonNull) {
            promotion = Optional.empty();
        } else {
            if (!promotionValue.isJsonPrimitive() || !promotionValue.getAsJsonPrimitive().isString()) {
                throw badRequest("bad_request", "El campo promotion debe ser texto o null.");
            }
            try {
                promotion = Optional.of(PieceType.valueOf(
                        promotionValue.getAsString().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                throw badRequest("bad_request", "La pieza de promoción no es válida.");
            }
        }
        return new Move(from, to, promotion);
    }

    private Square parseSquare(String coordinate) {
        if (coordinate == null || !SQUARE_PATTERN.matcher(coordinate).matches()) {
            throw badRequest("bad_request", "Las casillas deben usar coordenadas como e2.");
        }
        var normalized = coordinate.toLowerCase(Locale.ROOT);
        return new Square(normalized.charAt(0), Character.digit(normalized.charAt(1), 10));
    }

    private DrawResponse parseDrawResponse(String response) {
        if (response == null) {
            throw badRequest("bad_request", "La respuesta a la oferta es obligatoria.");
        }
        try {
            return DrawResponse.valueOf(response.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw badRequest("bad_request", "La respuesta debe ser ACCEPT o REJECT.");
        }
    }

    private void writeJson(Context context, int statusCode, Object body) {
        context.status(statusCode)
                .contentType("application/json")
                .result(gson.toJson(body));
    }

    private void writeError(Context context, int statusCode, String code, String message) {
        context.attribute(ERROR_RESPONSE_WRITTEN, true);
        writeJson(context, statusCode, new ErrorResponse(code, message));
    }

    private static ApiException badRequest(String code, String message) {
        return new ApiException(400, code, message);
    }

    private static String coordinate(Square square) {
        return new String(new char[] {square.file(), (char) ('0' + square.rank())});
    }

    private record RoomSummaryResponse(String roomCode, String hostAlias, int openSeats) {
        private static RoomSummaryResponse from(RoomSummary summary) {
            return new RoomSummaryResponse(summary.roomCode(), summary.hostAlias(), summary.openSeats());
        }
    }

    private record RoomStateResponse(
            String roomCode,
            String gameId,
            PositionResponse position,
            PieceColor sideToMove,
            RoomStatus status,
            List<MoveResponse> recentMoves,
            String result,
            String resultCause,
            PieceColor pendingDrawOfferFrom,
            String opponentPresence) {
        private static RoomStateResponse from(RoomState roomState) {
            return new RoomStateResponse(
                    roomState.roomCode(),
                    roomState.gameId(),
                    PositionResponse.from(roomState.position()),
                    roomState.sideToMove(),
                    roomState.status(),
                    roomState.moveHistory().stream().map(MoveResponse::from).toList(),
                    roomState.outcome().result().map(Enum::name).orElse(null),
                    roomState.outcome().cause().map(Enum::name).orElse(null),
                    roomState.pendingDrawOfferFrom().orElse(null),
                    roomState.opponentPresence().map(Enum::name).orElse(null));
        }
    }

    private record PositionResponse(
            List<PieceResponse> pieces,
            PieceColor sideToMove,
            List<String> castlingRights,
            String enPassantTarget,
            int halfmoveClock) {
        private static PositionResponse from(BoardPosition position) {
            var pieces = new ArrayList<PieceResponse>();
            for (char file = 'a'; file <= 'h'; file++) {
                for (int rank = 1; rank <= 8; rank++) {
                    var square = new Square(file, rank);
                    position.pieceAt(square).ifPresent(piece -> pieces.add(PieceResponse.from(square, piece)));
                }
            }
            var castlingRights = new ArrayList<String>();
            for (var color : PieceColor.values()) {
                for (var side : CastleSide.values()) {
                    if (position.canCastle(color, side)) {
                        castlingRights.add(CastlingRight.forColorAndSide(color, side).name());
                    }
                }
            }
            return new PositionResponse(
                    List.copyOf(pieces),
                    position.sideToMove(),
                    List.copyOf(castlingRights),
                    position.enPassantTarget().map(RoomHttpApi::coordinate).orElse(null),
                    position.halfmoveClock());
        }
    }

    private record PieceResponse(String square, PieceColor color, PieceType type) {
        private static PieceResponse from(Square square, Piece piece) {
            return new PieceResponse(coordinate(square), piece.color(), piece.type());
        }
    }

    private record LegalMovesResponse(List<LegalMoveResponse> moves) {
    }

    private record LegalMoveResponse(String from, String to, String promotion) {
        private static LegalMoveResponse from(Move move) {
            return new LegalMoveResponse(
                    coordinate(move.from()),
                    coordinate(move.to()),
                    move.promotion().map(Enum::name).orElse(null));
        }
    }

    private record MoveResponse(int ply, String from, String to, String promotion) {
        private static MoveResponse from(MoveRecord moveRecord) {
            return new MoveResponse(
                    moveRecord.ply(),
                    coordinate(moveRecord.move().from()),
                    coordinate(moveRecord.move().to()),
                    moveRecord.move().promotion().map(Enum::name).orElse(null));
        }
    }

    private record GameHistoryResponse(
            String gameId,
            List<GameHistory.Player> players,
            List<GameHistory.Move> orderedMoves,
            RoomStatus status,
            String result,
            String resultCause,
            GameTimestampsResponse timestamps) {
        private static GameHistoryResponse from(GameHistory history) {
            return new GameHistoryResponse(
                    history.gameId(),
                    history.players(),
                    history.orderedMoves(),
                    history.status(),
                    history.result().map(Enum::name).orElse(null),
                    history.resultCause().map(Enum::name).orElse(null),
                    new GameTimestampsResponse(
                            history.timestamps().createdAt().map(Object::toString).orElse(null),
                            history.timestamps().finishedAt().map(Object::toString).orElse(null)));
        }
    }

    private record GameTimestampsResponse(String createdAt, String finishedAt) {
    }

    private record PresenceUpdatedResponse(String opponentPresence) {
        private static PresenceUpdatedResponse from(PresenceUpdated presenceUpdated) {
            return new PresenceUpdatedResponse(
                    presenceUpdated.opponentPresence().map(Enum::name).orElse(null));
        }
    }

    private record ErrorResponse(String code, String message) {
    }

    private static final class ApiException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private final int statusCode;
        private final String code;

        private ApiException(int statusCode, String code, String message) {
            super(message);
            this.statusCode = statusCode;
            this.code = code;
        }

        private int statusCode() {
            return statusCode;
        }

        private String code() {
            return code;
        }
    }
}
