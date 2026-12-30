package es.ulpgc.is2.chess.infrastructure.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import es.ulpgc.is2.chess.application.RoomService;
import es.ulpgc.is2.chess.application.SecureRoomIdGenerator;
import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.CastlingRight;
import es.ulpgc.is2.chess.domain.ChessRules;
import es.ulpgc.is2.chess.domain.Piece;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.PieceType;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.Square;
import es.ulpgc.is2.chess.infrastructure.SqliteRoomRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.Map;
import java.util.Set;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RoomHttpContractTest {
    private static final String ALLOWED_ORIGIN = "http://localhost:8000";
    private static final String BLOCKED_ORIGIN = "http://example.test";

    @TempDir
    Path temporaryDirectory;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private Javalin server;
    private String baseUrl;
    private SqliteRoomRepository repository;

    @BeforeEach
    void startServer() {
        repository = new SqliteRoomRepository(temporaryDirectory.resolve("chess.db"));
        var service = new RoomService(repository, new SecureRoomIdGenerator(), new ChessRules());
        server = RoomHttpApi.create(service).start(0);
        baseUrl = "http://localhost:" + server.port();
    }

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void createsListsAndJoinsRoomsWithTheExpectedStatuses() throws Exception {
        var createdResponse = send("POST", "/api/rooms", "{\"alias\":\"White\"}", null, null);
        assertEquals(201, createdResponse.statusCode());
        var created = body(createdResponse);
        var roomCode = created.get("roomCode").getAsString();
        var hostSession = created.get("playerSessionId").getAsString();
        assertNotNull(created.get("gameId"));
        assertNotNull(created.get("assignedSide"));

        var listedBeforeJoin = send("GET", "/api/rooms", null, null, null);
        assertEquals(200, listedBeforeJoin.statusCode());
        assertEquals(1, json(listedBeforeJoin).getAsJsonArray().size());

        var waitingState = send(
                "GET",
                "/api/rooms/" + roomCode,
                null,
                hostSession,
                null);
        assertEquals(200, waitingState.statusCode());
        assertEquals("WAITING", body(waitingState).get("status").getAsString());

        var moveBeforeJoin = send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}",
                hostSession,
                null);
        assertEquals(409, moveBeforeJoin.statusCode());
        assertError(moveBeforeJoin, "game_not_started");

        var joinedResponse = send(
                "POST",
                "/api/rooms/" + roomCode + "/join",
                "{\"alias\":\"Black\"}",
                null,
                null);
        assertEquals(200, joinedResponse.statusCode());
        var joined = body(joinedResponse);
        var guestSession = joined.get("playerSessionId").getAsString();
        var thirdPlayer = send(
                "POST",
                "/api/rooms/" + roomCode + "/join",
                "{\"alias\":\"Third\"}",
                null,
                null);
        assertEquals(409, thirdPlayer.statusCode());
        assertError(thirdPlayer, "room_full");

        var stateResponse = send("GET", "/api/rooms/" + roomCode, null, hostSession, null);
        assertEquals(200, stateResponse.statusCode());
        var state = body(stateResponse);
        assertEquals("PLAYING", state.get("status").getAsString());
        assertEquals(0, state.getAsJsonArray("recentMoves").size());
        assertTrue(state.get("position").isJsonObject());
        assertTrue(state.get("pendingDrawOfferFrom").isJsonNull());
        assertTrue(state.get("result").isJsonNull());
        assertFalse(state.has("playerSessionId"));
        assertFalse(state.has("players"));

        var listedAfterJoin = send("GET", "/api/rooms", null, null, null);
        assertEquals(0, json(listedAfterJoin).getAsJsonArray().size());
        assertFalse(guestSession.isBlank());
    }

    @Test
    void rejectsIncompleteMalformedAndInvalidPathRequestsAsBadRequests() throws Exception {
        var missingAlias = send("POST", "/api/rooms", "{}", null, null);
        assertEquals(400, missingAlias.statusCode());
        assertError(missingAlias, "alias_required");

        var malformedJson = send("POST", "/api/rooms", "{\"alias\":}", null, null);
        assertEquals(400, malformedJson.statusCode());
        assertEquals("bad_request", body(malformedJson).get("code").getAsString());

        var wrongAliasType = send("POST", "/api/rooms", "{\"alias\":12}", null, null);
        assertEquals(400, wrongAliasType.statusCode());
        assertError(wrongAliasType, "bad_request");

        var missingJoinAlias = send(
                "POST",
                "/api/rooms/ABC123/join",
                "{}",
                null,
                null);
        assertEquals(400, missingJoinAlias.statusCode());
        assertError(missingJoinAlias, "alias_required");

        var malformedCode = send(
                "POST",
                "/api/rooms/short/join",
                "{\"alias\":\"Black\"}",
                null,
                null);
        assertEquals(400, malformedCode.statusCode());
        assertError(malformedCode, "room_code_invalid");

        var incompleteMove = send(
                "POST",
                "/api/rooms/ABC123/moves",
                "{\"from\":\"e2\"}",
                "session",
                null);
        assertEquals(400, incompleteMove.statusCode());
        assertError(incompleteMove, "bad_request");

        var missingPromotion = send(
                "POST",
                "/api/rooms/ABC123/moves",
                "{\"from\":\"e2\",\"to\":\"e4\"}",
                "session",
                null);
        assertEquals(400, missingPromotion.statusCode());
        assertError(missingPromotion, "bad_request");

        var malformedPromotion = send(
                "POST",
                "/api/rooms/ABC123/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":12}",
                "session",
                null);
        assertEquals(400, malformedPromotion.statusCode());
        assertError(malformedPromotion, "bad_request");

        var incompleteDrawResponse = send(
                "POST",
                "/api/rooms/ABC123/draw-offers/response",
                "{}",
                "session",
                null);
        assertEquals(400, incompleteDrawResponse.statusCode());
        assertError(incompleteDrawResponse, "bad_request");

        var unsupportedDrawResponse = send(
                "POST",
                "/api/rooms/ABC123/draw-offers/response",
                "{\"response\":\"MAYBE\"}",
                "session",
                null);
        assertEquals(400, unsupportedDrawResponse.statusCode());
        assertError(unsupportedDrawResponse, "bad_request");
    }

    @Test
    void rejectsUnknownRoomsAndInvalidSessionsWithoutExposingTokens() throws Exception {
        var missingRoute = send("GET", "/api/no-such-route", null, null, null);
        assertEquals(404, missingRoute.statusCode());
        assertError(missingRoute, "route_not_found");

        var missingRoom = send("GET", "/api/rooms/ABC123", null, "unknown-session", null);
        assertEquals(404, missingRoom.statusCode());
        assertError(missingRoom, "room_not_found");

        var missingJoin = send(
                "POST",
                "/api/rooms/ABC123/join",
                "{\"alias\":\"Black\"}",
                null,
                null);
        assertEquals(404, missingJoin.statusCode());
        assertError(missingJoin, "room_not_found");

        var created = createRoom("White");
        var roomCode = created.get("roomCode").getAsString();
        var invalidSession = send("GET", "/api/rooms/" + roomCode, null, "not-a-session", null);
        assertEquals(403, invalidSession.statusCode());
        assertError(invalidSession, "invalid_session");
        assertFalse(invalidSession.body().contains("not-a-session"));

        var missingAuthorization = send("GET", "/api/rooms/" + roomCode, null, null, null);
        assertEquals(403, missingAuthorization.statusCode());
        assertError(missingAuthorization, "invalid_session");
    }

    @Test
    void playsMovesAndLeavesStateUnchangedWhenMoveIsInvalidOrOutOfTurn() throws Exception {
        var created = createRoom("White");
        var roomCode = created.get("roomCode").getAsString();
        var whiteSession = created.get("playerSessionId").getAsString();
        var joined = joinRoom(roomCode, "Black");
        var blackSession = joined.get("playerSessionId").getAsString();

        var initial = send("GET", "/api/rooms/" + roomCode, null, whiteSession, null);
        var initialPosition = body(initial).get("position").toString();

        var illegalMove = send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e2\",\"to\":\"e5\",\"promotion\":null}",
                whiteSession,
                null);
        assertEquals(400, illegalMove.statusCode());
        assertError(illegalMove, "invalid_move");
        var afterIllegalMove = send("GET", "/api/rooms/" + roomCode, null, whiteSession, null);
        assertEquals(initialPosition, body(afterIllegalMove).get("position").toString());
        assertEquals(0, body(afterIllegalMove).getAsJsonArray("recentMoves").size());

        var outOfTurnMove = send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e7\",\"to\":\"e5\",\"promotion\":null}",
                blackSession,
                null);
        assertEquals(409, outOfTurnMove.statusCode());
        assertError(outOfTurnMove, "not_your_turn");
        var afterOutOfTurnMove = send("GET", "/api/rooms/" + roomCode, null, whiteSession, null);
        assertEquals(initialPosition, body(afterOutOfTurnMove).get("position").toString());

        var legalMove = send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}",
                whiteSession,
                null);
        assertEquals(200, legalMove.statusCode());
        assertEquals(1, body(legalMove).getAsJsonArray("recentMoves").size());
        assertEquals("BLACK", body(legalMove).get("sideToMove").getAsString());
    }

    @Test
    void offersAndRespondsToDrawOffersAndReportsStateConflicts() throws Exception {
        var created = createRoom("White");
        var roomCode = created.get("roomCode").getAsString();
        var whiteSession = created.get("playerSessionId").getAsString();
        var blackSession = joinRoom(roomCode, "Black").get("playerSessionId").getAsString();

        var responseWithoutOffer = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers/response",
                "{\"response\":\"REJECT\"}",
                blackSession,
                null);
        assertEquals(409, responseWithoutOffer.statusCode());
        assertError(responseWithoutOffer, "no_pending_draw_offer");

        var unexpectedOfferBody = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers",
                "{}",
                whiteSession,
                null);
        assertEquals(400, unexpectedOfferBody.statusCode());
        assertError(unexpectedOfferBody, "bad_request");

        var offer = send("POST", "/api/rooms/" + roomCode + "/draw-offers", null, whiteSession, null);
        assertEquals(200, offer.statusCode());
        assertEquals("WHITE", body(offer).get("pendingDrawOfferFrom").getAsString());

        var duplicateOffer = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers",
                null,
                whiteSession,
                null);
        assertEquals(409, duplicateOffer.statusCode());
        assertError(duplicateOffer, "draw_offer_already_pending");

        var ownOfferResponse = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers/response",
                "{\"response\":\"ACCEPT\"}",
                whiteSession,
                null);
        assertEquals(409, ownOfferResponse.statusCode());
        assertError(ownOfferResponse, "not_draw_offer_recipient");

        var rejection = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers/response",
                "{\"response\":\"REJECT\"}",
                blackSession,
                null);
        assertEquals(200, rejection.statusCode());
        assertTrue(body(rejection).get("pendingDrawOfferFrom").isJsonNull());
        assertEquals("PLAYING", body(rejection).get("status").getAsString());

        send("POST", "/api/rooms/" + roomCode + "/draw-offers", null, whiteSession, null);
        var acceptance = send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers/response",
                "{\"response\":\"ACCEPT\"}",
                blackSession,
                null);
        assertEquals(200, acceptance.statusCode());
        assertEquals("FINISHED", body(acceptance).get("status").getAsString());
        assertEquals("AGREEMENT", body(acceptance).get("resultCause").getAsString());

        var finishedGameMove = send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}",
                whiteSession,
                null);
        assertEquals(409, finishedGameMove.statusCode());
        assertError(finishedGameMove, "game_finished");
    }

    @Test
    void retrievesAuthorizedGameHistoryWithoutChangingTheGame() throws Exception {
        var created = createRoom("White");
        var roomCode = created.get("roomCode").getAsString();
        var gameId = created.get("gameId").getAsString();
        var whiteSession = created.get("playerSessionId").getAsString();
        var joined = joinRoom(roomCode, "Black");
        var blackSession = joined.get("playerSessionId").getAsString();

        var unfinished = send("GET", "/api/games/by-room/" + roomCode + "/history", null, null, null);
        assertEquals(409, unfinished.statusCode());
        assertError(unfinished, "game_not_finished");
        assertEquals(200, send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}",
                whiteSession,
                null).statusCode());
        assertEquals(200, send(
                "POST",
                "/api/rooms/" + roomCode + "/moves",
                "{\"from\":\"e7\",\"to\":\"e5\",\"promotion\":null}",
                blackSession,
                null).statusCode());
        send("POST", "/api/rooms/" + roomCode + "/draw-offers", null, whiteSession, null);
        assertEquals(200, send(
                "POST",
                "/api/rooms/" + roomCode + "/draw-offers/response",
                "{\"response\":\"ACCEPT\"}",
                blackSession,
                null).statusCode());

        var historyResponse = send("GET", "/api/games/" + gameId + "/history", null, whiteSession, null);
        assertEquals(200, historyResponse.statusCode());
        var history = body(historyResponse);
        assertEquals(gameId, history.get("gameId").getAsString());
        assertEquals("FINISHED", history.get("status").getAsString());
        assertEquals("DRAW", history.get("result").getAsString());
        assertEquals("AGREEMENT", history.get("resultCause").getAsString());
        assertEquals("White", history.getAsJsonArray("players").get(0)
                .getAsJsonObject().get("alias").getAsString());
        assertEquals("Black", history.getAsJsonArray("players").get(1)
                .getAsJsonObject().get("alias").getAsString());
        var moves = history.getAsJsonArray("orderedMoves");
        assertEquals(2, moves.size());
        assertEquals(1, moves.get(0).getAsJsonObject().get("ply").getAsInt());
        assertEquals("e2", moves.get(0).getAsJsonObject().get("from").getAsString());
        assertEquals(2, moves.get(1).getAsJsonObject().get("ply").getAsInt());
        assertEquals("e5", moves.get(1).getAsJsonObject().get("to").getAsString());
        assertTrue(history.getAsJsonObject("timestamps").has("createdAt"));
        assertTrue(history.getAsJsonObject("timestamps").has("finishedAt"));
        assertFalse(history.getAsJsonObject("timestamps").get("createdAt").isJsonNull());
        assertFalse(history.getAsJsonObject("timestamps").get("finishedAt").isJsonNull());

        var blackHistory = send("GET", "/api/games/" + gameId + "/history", null, blackSession, null);
        assertEquals(200, blackHistory.statusCode());
        assertEquals(history, body(blackHistory));

        var beforePublicRead = storedPayload(roomCode);
        var publicHistory = send("GET", "/api/games/by-room/" + roomCode.toLowerCase() + "/history",
                null, null, null);
        assertEquals(200, publicHistory.statusCode());
        assertEquals(history, body(publicHistory));
        assertFalse(publicHistory.body().contains(whiteSession));
        assertFalse(publicHistory.body().contains(blackSession));
        assertEquals(beforePublicRead, storedPayload(roomCode));

        var unauthorized = send("GET", "/api/games/" + gameId + "/history", null, "outsider", null);
        assertEquals(403, unauthorized.statusCode());
        assertError(unauthorized, "invalid_session");

        var missing = send("GET", "/api/games/unknown-game/history", null, whiteSession, null);
        assertEquals(404, missing.statusCode());
        assertError(missing, "game_not_found");

        var malformed = send("GET", "/api/games/%20/history", null, whiteSession, null);
        assertEquals(400, malformed.statusCode());
        assertError(malformed, "bad_request");

        var missingAuthorization = send("GET", "/api/games/" + gameId + "/history", null, null, null);
        assertEquals(403, missingAuthorization.statusCode());
        assertError(missingAuthorization, "invalid_session");

        var currentState = send("GET", "/api/rooms/" + roomCode, null, whiteSession, null);
        assertEquals("FINISHED", body(currentState).get("status").getAsString());
        assertEquals(2, body(currentState).getAsJsonArray("recentMoves").size());
    }

    @Test
    void legalMoveQueryChecksSessionStateAndInputWithoutMutatingRoom() throws Exception {
        var created = createRoom("White");
        var code = created.get("roomCode").getAsString();
        var white = created.get("playerSessionId").getAsString();
        var path = "/api/rooms/" + code + "/legal-moves";
        var waiting = send("GET", path + "?from=e2", null, white, null);
        assertEquals(409, waiting.statusCode());
        assertError(waiting, "game_not_started");
        var waitingHistory = send("GET", "/api/games/by-room/" + code + "/history", null, null, null);
        assertEquals(409, waitingHistory.statusCode());
        assertError(waitingHistory, "game_not_finished");
        var black = joinRoom(code, "Black").get("playerSessionId").getAsString();
        var before = body(send("GET", "/api/rooms/" + code, null, white, null));
        var storedBefore = storedPayload(code);

        var response = send("GET", path + "?from=E2", null, white, null);
        assertEquals(200, response.statusCode());
        assertEquals(JsonParser.parseString(
                "{\"moves\":[{\"from\":\"e2\",\"to\":\"e3\",\"promotion\":null},"
                + "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}]}"), body(response));
        assertEquals(0, body(send("GET", path + "?from=e7", null, white, null))
                .getAsJsonArray("moves").size());
        assertEquals(0, body(send("GET", path + "?from=e3", null, white, null))
                .getAsJsonArray("moves").size());

        var noAuth = send("GET", path + "?from=e2", null, null, null);
        assertEquals(403, noAuth.statusCode());
        assertError(noAuth, "invalid_session");
        var outsider = send("GET", path + "?from=e2", null, "outsider", null);
        assertEquals(403, outsider.statusCode());
        assertError(outsider, "invalid_session");
        var wrongTurn = send("GET", path + "?from=e2", null, black, null);
        assertEquals(409, wrongTurn.statusCode());
        assertError(wrongTurn, "not_your_turn");
        for (var query : new String[] {"", "?from=", "?from=i2", "?from=e2&from=e4"}) {
            var invalid = send("GET", path + query, null, white, null);
            assertEquals(400, invalid.statusCode());
            assertError(invalid, "bad_request");
        }
        var missing = send("GET", "/api/rooms/ZZZ999/legal-moves?from=e2", null, white, null);
        assertEquals(404, missing.statusCode());
        assertError(missing, "room_not_found");
        var invalidRoom = send("GET", "/api/games/by-room/short/history", null, null, null);
        assertEquals(400, invalidRoom.statusCode());
        assertError(invalidRoom, "room_code_invalid");
        var missingHistory = send("GET", "/api/games/by-room/ZZZ999/history", null, null, null);
        assertEquals(404, missingHistory.statusCode());
        assertError(missingHistory, "room_not_found");
        assertEquals(before, body(send("GET", "/api/rooms/" + code, null, white, null)));
        assertEquals(storedBefore, storedPayload(code));

        assertEquals(200, send("POST", "/api/rooms/" + code + "/moves",
                "{\"from\":\"e2\",\"to\":\"e4\",\"promotion\":null}", white, null).statusCode());
        var blackMoves = send("GET", path + "?from=e7", null, black, null);
        assertEquals(200, blackMoves.statusCode());
        assertEquals(2, body(blackMoves).getAsJsonArray("moves").size());
        var whiteOutOfTurn = send("GET", path + "?from=e4", null, white, null);
        assertEquals(409, whiteOutOfTurn.statusCode());
        assertError(whiteOutOfTurn, "not_your_turn");

        send("POST", "/api/rooms/" + code + "/draw-offers", null, white, null);
        send("POST", "/api/rooms/" + code + "/draw-offers/response",
                "{\"response\":\"ACCEPT\"}", black, null);
        var finished = send("GET", path + "?from=e2", null, white, null);
        assertEquals(409, finished.statusCode());
        assertError(finished, "game_finished");
    }

    @Test
    void serializesAllPromotionChoices() throws Exception {
        var created = createRoom("White");
        var code = created.get("roomCode").getAsString();
        var white = created.get("playerSessionId").getAsString();
        joinRoom(code, "Black");
        var position = BoardPosition.reconstruct(Map.of(
                new Square('e', 1), new Piece(PieceColor.WHITE, PieceType.KING),
                new Square('h', 8), new Piece(PieceColor.BLACK, PieceType.KING),
                new Square('a', 7), new Piece(PieceColor.WHITE, PieceType.PAWN)),
                PieceColor.WHITE, Set.of(), null, 0);
        setPosition(code, position);
        var before = storedPayload(code);
        var response = send("GET", "/api/rooms/" + code + "/legal-moves?from=a7", null, white, null);
        assertEquals(200, response.statusCode());
        var moves = body(response).getAsJsonArray("moves");
        assertEquals(4, moves.size());
        var promotions = new java.util.HashSet<String>();
        for (var element : moves) {
            var move = element.getAsJsonObject();
            assertEquals("a7", move.get("from").getAsString());
            assertEquals("a8", move.get("to").getAsString());
            promotions.add(move.get("promotion").getAsString());
        }
        assertEquals(Set.of("QUEEN", "ROOK", "BISHOP", "KNIGHT"), promotions);
        assertEquals(before, storedPayload(code));
        assertEquals(new Piece(PieceColor.WHITE, PieceType.PAWN),
                repository.findByCode(code).orElseThrow().position().pieceAt(new Square('a', 7)).orElseThrow());
    }

    @Test
    void legalMoveHttpResponseHonorsCheckCastlingAndEnPassant() throws Exception {
        var created = createRoom("White");
        var code = created.get("roomCode").getAsString();
        var white = created.get("playerSessionId").getAsString();
        joinRoom(code, "Black");
        var whiteKing = new Piece(PieceColor.WHITE, PieceType.KING);
        var whiteRook = new Piece(PieceColor.WHITE, PieceType.ROOK);
        var blackKing = new Piece(PieceColor.BLACK, PieceType.KING);
        var blackRook = new Piece(PieceColor.BLACK, PieceType.ROOK);
        setPosition(code, BoardPosition.reconstruct(Map.of(
                new Square('e', 1), whiteKing, new Square('h', 1), whiteRook,
                new Square('a', 8), blackKing), PieceColor.WHITE,
                Set.of(CastlingRight.WHITE_KING_SIDE), null, 0));
        assertTrue(moveDestinations(code, white, "e1").contains("g1"));
        setPosition(code, BoardPosition.reconstruct(Map.of(
                new Square('e', 1), whiteKing, new Square('a', 1), whiteRook,
                new Square('a', 8), blackKing, new Square('e', 8), blackRook),
                PieceColor.WHITE, Set.of(), null, 0));
        assertTrue(moveDestinations(code, white, "a1").isEmpty());
        assertFalse(moveDestinations(code, white, "e1").contains("e2"));
        setPosition(code, BoardPosition.reconstruct(Map.of(
                new Square('e', 1), whiteKing, new Square('h', 8), blackKing,
                new Square('e', 5), new Piece(PieceColor.WHITE, PieceType.PAWN),
                new Square('d', 5), new Piece(PieceColor.BLACK, PieceType.PAWN)),
                PieceColor.WHITE, Set.of(), new Square('d', 6), 0));
        var before = storedPayload(code);
        assertTrue(moveDestinations(code, white, "e5").contains("d6"));
        assertEquals(before, storedPayload(code));
    }

    private Set<String> moveDestinations(String code, String session, String from) throws Exception {
        var response = send("GET", "/api/rooms/" + code + "/legal-moves?from=" + from, null, session, null);
        assertEquals(200, response.statusCode());
        var destinations = new java.util.HashSet<String>();
        for (var move : body(response).getAsJsonArray("moves")) {
            destinations.add(move.getAsJsonObject().get("to").getAsString());
        }
        return destinations;
    }

    private void setPosition(String code, BoardPosition position) {
        var original = repository.findByCode(code).orElseThrow();
        var prepared = new Room(original.roomCode(), original.gameId(), original.status(),
                original.players(), position, original.moveHistory(), original.outcome(),
                original.pendingDrawOfferFrom(), original.createdAt(), original.finishedAt());
        assertTrue(repository.replaceIfUnchanged(original, prepared));
    }

    private String storedPayload(String code) throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + temporaryDirectory.resolve("chess.db"));
                var statement = connection.prepareStatement("SELECT payload FROM rooms WHERE room_code = ?")) {
            statement.setString(1, code);
            try (var result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getString("payload");
            }
        }
    }

    @Test
    void recordsHeartbeatsAndReturnsNotFoundForUnknownRoomOperations() throws Exception {
        var created = createRoom("White");
        var roomCode = created.get("roomCode").getAsString();
        var whiteSession = created.get("playerSessionId").getAsString();
        var blackSession = joinRoom(roomCode, "Black").get("playerSessionId").getAsString();

        var heartbeat = send("POST", "/api/rooms/" + roomCode + "/heartbeat", null, whiteSession, null);
        assertEquals(200, heartbeat.statusCode());
        assertEquals("ONLINE", body(heartbeat).get("opponentPresence").getAsString());
        var state = send("GET", "/api/rooms/" + roomCode, null, blackSession, null);
        assertEquals(200, state.statusCode());
        assertEquals("ONLINE", body(state).get("opponentPresence").getAsString());

        var unknownRoomHeartbeat = send(
                "POST",
                "/api/rooms/ZZZ999/heartbeat",
                null,
                whiteSession,
                null);
        assertEquals(404, unknownRoomHeartbeat.statusCode());
        assertError(unknownRoomHeartbeat, "room_not_found");
    }

    @Test
    void restrictsCorsToTheLocalFrontendOriginIncludingAuthorizationPreflight() throws Exception {
        var allowedOriginResponse = send("GET", "/api/rooms", null, null, ALLOWED_ORIGIN);
        assertEquals(ALLOWED_ORIGIN, allowedOriginResponse.headers()
                .firstValue("Access-Control-Allow-Origin")
                .orElseThrow());

        var blockedOriginResponse = send("GET", "/api/rooms", null, null, BLOCKED_ORIGIN);
        assertTrue(blockedOriginResponse.headers().firstValue("Access-Control-Allow-Origin").isEmpty());

        var preflight = HttpRequest.newBuilder(URI.create(baseUrl + "/api/rooms"))
                .header("Origin", ALLOWED_ORIGIN)
                .header("Access-Control-Request-Method", "POST")
                .header("Access-Control-Request-Headers", "authorization,content-type")
                .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
                .build();
        var preflightResponse = httpClient.send(preflight, HttpResponse.BodyHandlers.ofString());
        assertEquals(ALLOWED_ORIGIN, preflightResponse.headers()
                .firstValue("Access-Control-Allow-Origin")
                .orElseThrow());
        assertTrue(preflightResponse.headers()
                .firstValue("Access-Control-Allow-Headers")
                .orElse("")
                .toLowerCase()
                .contains("authorization"));
    }

    private JsonObject createRoom(String alias) throws Exception {
        return body(send("POST", "/api/rooms", "{\"alias\":\"" + alias + "\"}", null, null));
    }

    private JsonObject joinRoom(String roomCode, String alias) throws Exception {
        return body(send(
                "POST",
                "/api/rooms/" + roomCode + "/join",
                "{\"alias\":\"" + alias + "\"}",
                null,
                null));
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String body,
            String playerSessionId,
            String origin) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(baseUrl + path));
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        if (playerSessionId != null) {
            builder.header("Authorization", "Bearer " + playerSessionId);
        }
        if (origin != null) {
            builder.header("Origin", origin);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonObject body(HttpResponse<String> response) {
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private JsonElement json(HttpResponse<String> response) {
        return JsonParser.parseString(response.body());
    }

    private void assertError(HttpResponse<String> response, String expectedCode) {
        var error = body(response);
        assertEquals(expectedCode, error.get("code").getAsString());
        assertTrue(error.get("message").getAsString().length() > 0);
        assertFalse(error.has("stackTrace"));
        assertFalse(error.has("playerSessionId"));
    }
}
