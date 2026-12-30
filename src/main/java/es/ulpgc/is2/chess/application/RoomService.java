package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.ChessRules;
import es.ulpgc.is2.chess.domain.DrawResponse;
import es.ulpgc.is2.chess.domain.IllegalMove;
import es.ulpgc.is2.chess.domain.LegalMove;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import es.ulpgc.is2.chess.domain.Square;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class RoomService {
    private static final int MAX_ROOM_CODE_ATTEMPTS = 10;
    private static final int MAX_ALIAS_CODE_POINTS = 32;
    private static final Pattern ROOM_CODE_PATTERN = Pattern.compile("[A-Z0-9]{6}");

    private final RoomRepository repository;
    private final RoomIdGenerator idGenerator;
    private final ChessRules chessRules;
    private final Clock clock;

    public RoomService(RoomRepository repository, RoomIdGenerator idGenerator) {
        this(repository, idGenerator, new ChessRules(), Clock.systemUTC());
    }

    public RoomService(
            RoomRepository repository,
            RoomIdGenerator idGenerator,
            ChessRules chessRules) {
        this(repository, idGenerator, chessRules, Clock.systemUTC());
    }

    public RoomService(
            RoomRepository repository,
            RoomIdGenerator idGenerator,
            ChessRules chessRules,
            Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
        this.chessRules = Objects.requireNonNull(chessRules, "chessRules");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public CreateRoomResult createRoom(String alias) {
        var normalizedAlias = normalizeAlias(alias);
        var validationError = validateAlias(normalizedAlias);
        if (validationError.isPresent()) {
            return validationError.orElseThrow();
        }
        var aliasValue = normalizedAlias.orElseThrow();

        for (int attempt = 0; attempt < MAX_ROOM_CODE_ATTEMPTS; attempt++) {
            var roomCode = idGenerator.nextRoomCode();
            if (!isRoomCode(roomCode)) {
                throw new IllegalStateException("Room ID generator produced an invalid room code");
            }
            var gameId = requireGeneratedId(idGenerator.nextGameId(), "game ID");
            var sessionId = requireGeneratedId(idGenerator.nextPlayerSessionId(), "player session ID");
            var host = new RoomPlayer(aliasValue, sessionId, PieceColor.WHITE);
            var room = Room.waiting(roomCode, gameId, host, clock.instant());
            if (repository.saveIfAbsent(room)) {
                return new RoomCreated(roomCode, gameId, sessionId, PieceColor.WHITE);
            }
        }
        throw new IllegalStateException(
                "Could not generate an unused room code after " + MAX_ROOM_CODE_ATTEMPTS + " attempts");
    }

    public List<RoomSummary> listOpenRooms() {
        var now = clock.instant();
        return repository.findAll().stream()
                .filter(room -> room.status() == RoomStatus.WAITING)
                .filter(room -> RoomState.presenceAt(room.players().getFirst(), now) == PlayerPresence.ONLINE)
                .sorted(Comparator.comparing(Room::roomCode))
                .map(room -> new RoomSummary(
                        room.roomCode(),
                        room.players().getFirst().alias(),
                        1))
                .toList();
    }

    public JoinRoomResult joinRoom(String roomCode, String alias) {
        var normalizedCode = normalizeRoomCode(roomCode);
        if (normalizedCode.isEmpty()) {
            return new InvalidInput(roomCode == null || roomCode.isBlank()
                    ? InvalidInputReason.ROOM_CODE_REQUIRED
                    : InvalidInputReason.ROOM_CODE_INVALID);
        }
        var normalizedAlias = normalizeAlias(alias);
        var validationError = validateAlias(normalizedAlias);
        if (validationError.isPresent()) {
            return validationError.orElseThrow();
        }
        var aliasValue = normalizedAlias.orElseThrow();

        var code = normalizedCode.orElseThrow();
        var room = repository.findByCode(code);
        if (room.isEmpty()) {
            return new RoomNotFound(code);
        }
        var currentRoom = room.orElseThrow();
        if (currentRoom.status() != RoomStatus.WAITING) {
            return new RoomFull(code);
        }

        var sessionId = requireGeneratedId(idGenerator.nextPlayerSessionId(), "player session ID");
        var guest = new RoomPlayer(aliasValue, sessionId, PieceColor.BLACK, clock.instant());
        while (true) {
            var joinedRoom = currentRoom.join(guest);
            if (repository.replaceIfUnchanged(currentRoom, joinedRoom)) {
                return new RoomJoined(
                        code,
                        joinedRoom.gameId(),
                        sessionId,
                        PieceColor.BLACK);
            }
            var latestRoom = repository.findByCode(code);
            if (latestRoom.isEmpty()) {
                return new RoomNotFound(code);
            }
            currentRoom = latestRoom.orElseThrow();
            if (currentRoom.status() != RoomStatus.WAITING) {
                return new RoomFull(code);
            }
        }
    }

    public RoomOperationResult playMove(String roomCode, String playerSessionId, Move move) {
        Objects.requireNonNull(move, "move");
        while (true) {
            var lookup = findRoomForOperation(roomCode, playerSessionId);
            if (lookup.error().isPresent()) {
                return lookup.error().orElseThrow();
            }
            var room = lookup.room().orElseThrow();
            if (room.status() == RoomStatus.WAITING) {
                return new GameNotStarted();
            }
            if (room.status() == RoomStatus.FINISHED) {
                return new GameFinished();
            }

            var playerSide = playerSide(room, playerSessionId);
            if (playerSide != room.position().sideToMove()) {
                return new NotYourTurn();
            }
            var validation = chessRules.evaluateMove(room.position(), move);
            if (validation instanceof IllegalMove illegalMove) {
                return new InvalidMove(illegalMove.reason());
            }
            var nextPosition = ((LegalMove) validation).position();
            var nextHistory = new ArrayList<>(room.moveHistory());
            nextHistory.add(new MoveRecord(nextHistory.size() + 1, move, nextPosition));
            var nextOutcome = chessRules.evaluateOutcome(nextPosition, nextHistory);
            var updatedRoom = room.recordMove(move, nextPosition, nextOutcome, clock.instant());
            if (repository.replaceIfUnchanged(room, updatedRoom)) {
                return RoomState.from(updatedRoom, playerSessionId, clock.instant());
            }
        }
    }

    public RoomOperationResult getLegalMoves(String roomCode, String playerSessionId, Square from) {
        Objects.requireNonNull(from, "from");
        var lookup = findRoomForOperation(roomCode, playerSessionId);
        if (lookup.error().isPresent()) {
            return lookup.error().orElseThrow();
        }
        var room = lookup.room().orElseThrow();
        if (room.status() == RoomStatus.WAITING) {
            return new GameNotStarted();
        }
        if (room.status() == RoomStatus.FINISHED) {
            return new GameFinished();
        }
        if (playerSide(room, playerSessionId) != room.position().sideToMove()) {
            return new NotYourTurn();
        }
        return new LegalMoves(chessRules.legalMovesFrom(room.position(), from));
    }

    public RoomOperationResult offerDraw(String roomCode, String playerSessionId) {
        while (true) {
            var lookup = findRoomForOperation(roomCode, playerSessionId);
            if (lookup.error().isPresent()) {
                return lookup.error().orElseThrow();
            }
            var room = lookup.room().orElseThrow();
            if (room.status() == RoomStatus.WAITING) {
                return new GameNotStarted();
            }
            if (room.status() == RoomStatus.FINISHED) {
                return new GameFinished();
            }
            if (room.pendingDrawOfferFrom().isPresent()) {
                return new DrawOfferAlreadyPending();
            }
            var updatedRoom = room.offerDraw(playerSide(room, playerSessionId));
            if (repository.replaceIfUnchanged(room, updatedRoom)) {
                return RoomState.from(updatedRoom, playerSessionId, clock.instant());
            }
        }
    }

    public RoomOperationResult respondToDrawOffer(
            String roomCode,
            String playerSessionId,
            DrawResponse response) {
        Objects.requireNonNull(response, "response");
        while (true) {
            var lookup = findRoomForOperation(roomCode, playerSessionId);
            if (lookup.error().isPresent()) {
                return lookup.error().orElseThrow();
            }
            var room = lookup.room().orElseThrow();
            if (room.status() == RoomStatus.WAITING) {
                return new GameNotStarted();
            }
            if (room.status() == RoomStatus.FINISHED) {
                return new GameFinished();
            }
            if (room.pendingDrawOfferFrom().isEmpty()) {
                return new NoPendingDrawOffer();
            }
            var respondingSide = playerSide(room, playerSessionId);
            if (room.pendingDrawOfferFrom().orElseThrow() == respondingSide) {
                return new NotDrawOfferRecipient();
            }
            var updatedRoom = room.respondToDrawOffer(respondingSide, response, clock.instant());
            if (repository.replaceIfUnchanged(room, updatedRoom)) {
                return RoomState.from(updatedRoom, playerSessionId, clock.instant());
            }
        }
    }

    public RoomOperationResult getRoomState(String roomCode, String playerSessionId) {
        var lookup = findRoomForOperation(roomCode, playerSessionId);
        if (lookup.error().isPresent()) {
            return lookup.error().orElseThrow();
        }
        return RoomState.from(lookup.room().orElseThrow(), playerSessionId, clock.instant());
    }

    public RoomOperationResult getGameHistory(String gameId, String playerSessionId) {
        if (gameId == null || gameId.isBlank() || gameId.length() > 128) {
            return new GameNotFound(gameId == null ? "" : gameId);
        }
        if (playerSessionId == null || playerSessionId.isBlank()) {
            return new InvalidSession();
        }
        var room = repository.findByGameId(gameId);
        if (room.isEmpty()) {
            return new GameNotFound(gameId);
        }
        var foundRoom = room.orElseThrow();
        if (foundRoom.players().stream()
                .noneMatch(player -> player.playerSessionId().equals(playerSessionId))) {
            return new InvalidSession();
        }
        return gameHistory(foundRoom);
    }

    public RoomOperationResult getFinishedGameHistoryByRoom(String roomCode) {
        var normalizedCode = normalizeRoomCode(roomCode);
        if (normalizedCode.isEmpty()) {
            return new RoomNotFound(roomCode == null ? "" : roomCode);
        }
        var room = repository.findByCode(normalizedCode.orElseThrow());
        if (room.isEmpty()) {
            return new RoomNotFound(normalizedCode.orElseThrow());
        }
        var foundRoom = room.orElseThrow();
        if (foundRoom.status() != RoomStatus.FINISHED) {
            return new GameNotFinished();
        }
        return gameHistory(foundRoom);
    }

    private GameHistory gameHistory(Room foundRoom) {
        return new GameHistory(
                foundRoom.gameId(),
                foundRoom.players().stream()
                        .map(player -> new GameHistory.Player(player.alias(), player.side()))
                        .toList(),
                foundRoom.moveHistory().stream()
                        .map(move -> new GameHistory.Move(
                                move.ply(),
                                coordinate(move.move().from()),
                                coordinate(move.move().to()),
                                move.move().promotion().map(Enum::name).orElse(null)))
                        .toList(),
                foundRoom.status(),
                foundRoom.outcome().result(),
                foundRoom.outcome().cause(),
                new GameHistory.Timestamps(foundRoom.createdAt(), foundRoom.finishedAt()));
    }

    public RoomOperationResult heartbeat(String roomCode, String playerSessionId) {
        while (true) {
            var lookup = findRoomForOperation(roomCode, playerSessionId);
            if (lookup.error().isPresent()) {
                return lookup.error().orElseThrow();
            }
            var room = lookup.room().orElseThrow();
            var now = clock.instant();
            var updatedRoom = room.recordHeartbeat(playerSessionId, now);
            if (repository.replaceIfUnchanged(room, updatedRoom)) {
                var opponentPresence = updatedRoom.players().stream()
                        .filter(player -> !player.playerSessionId().equals(playerSessionId))
                        .findFirst()
                        .map(player -> RoomState.presenceAt(player, now));
                return new PresenceUpdated(opponentPresence);
            }
        }
    }

    private RoomLookup findRoomForOperation(String roomCode, String playerSessionId) {
        var normalizedCode = normalizeRoomCode(roomCode);
        if (normalizedCode.isEmpty()) {
            return RoomLookup.failed(new RoomNotFound(roomCode == null ? "" : roomCode));
        }
        if (playerSessionId == null || playerSessionId.isBlank()) {
            return RoomLookup.failed(new InvalidSession());
        }
        var code = normalizedCode.orElseThrow();
        var room = repository.findByCode(code);
        if (room.isEmpty()) {
            return RoomLookup.failed(new RoomNotFound(code));
        }
        var foundRoom = room.orElseThrow();
        if (foundRoom.players().stream()
                .noneMatch(player -> player.playerSessionId().equals(playerSessionId))) {
            return RoomLookup.failed(new InvalidSession());
        }
        return RoomLookup.found(foundRoom);
    }

    private PieceColor playerSide(Room room, String playerSessionId) {
        return room.players().stream()
                .filter(player -> player.playerSessionId().equals(playerSessionId))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Validated player session disappeared"))
                .side();
    }

    private record RoomLookup(Optional<Room> room, Optional<RoomOperationResult> error) {
        private RoomLookup {
            Objects.requireNonNull(room, "room");
            Objects.requireNonNull(error, "error");
            if (room.isPresent() == error.isPresent()) {
                throw new IllegalArgumentException("Room lookup must contain exactly one result");
            }
        }

        private static RoomLookup found(Room room) {
            return new RoomLookup(Optional.of(room), Optional.empty());
        }

        private static RoomLookup failed(RoomOperationResult error) {
            return new RoomLookup(Optional.empty(), Optional.of(error));
        }
    }

    private Optional<String> normalizeAlias(String alias) {
        if (alias == null) {
            return Optional.empty();
        }
        var normalized = alias.strip();
        return normalized.isEmpty() ? Optional.empty() : Optional.of(normalized);
    }

    private Optional<InvalidInput> validateAlias(Optional<String> normalizedAlias) {
        if (normalizedAlias.isEmpty()) {
            return Optional.of(new InvalidInput(InvalidInputReason.ALIAS_REQUIRED));
        }
        var alias = normalizedAlias.orElseThrow();
        if (alias.codePointCount(0, alias.length()) > MAX_ALIAS_CODE_POINTS) {
            return Optional.of(new InvalidInput(InvalidInputReason.ALIAS_TOO_LONG));
        }
        return Optional.empty();
    }

    private Optional<String> normalizeRoomCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return Optional.empty();
        }
        var normalized = roomCode.strip().toUpperCase(Locale.ROOT);
        return isRoomCode(normalized) ? Optional.of(normalized) : Optional.empty();
    }

    private boolean isRoomCode(String roomCode) {
        return roomCode != null && ROOM_CODE_PATTERN.matcher(roomCode).matches();
    }

    private String coordinate(Square square) {
        return new String(new char[] {square.file(), (char) ('0' + square.rank())});
    }

    private String requireGeneratedId(String value, String idName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Room ID generator produced an empty " + idName);
        }
        return value;
    }
}
