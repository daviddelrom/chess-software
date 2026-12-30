package es.ulpgc.is2.chess.infrastructure;

import es.ulpgc.is2.chess.application.RoomCreated;
import es.ulpgc.is2.chess.application.RoomIdGenerator;
import es.ulpgc.is2.chess.application.RoomRepository;
import es.ulpgc.is2.chess.application.RoomService;
import es.ulpgc.is2.chess.application.RoomState;
import es.ulpgc.is2.chess.application.RoomJoined;
import es.ulpgc.is2.chess.domain.DrawResponse;
import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.CastleSide;
import es.ulpgc.is2.chess.domain.CastlingRight;
import es.ulpgc.is2.chess.domain.GameOutcome;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Piece;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import es.ulpgc.is2.chess.domain.Square;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.List;
import java.util.HashMap;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqliteRoomRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsRoomPlayersPositionMoveHistoryAndDrawOfferAcrossRestart() {
        var databasePath = temporaryDirectory.resolve("rooms.db");
        var repository = new SqliteRoomRepository(databasePath);
        var service = service(repository);
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        var joined = assertInstanceOf(RoomJoined.class, service.joinRoom(created.roomCode(), "Luis"));
        var currentState = assertInstanceOf(
                RoomState.class,
                service.playMove(created.roomCode(), created.playerSessionId(), move("e2", "e4")));
        assertInstanceOf(
                RoomState.class,
                service.offerDraw(created.roomCode(), created.playerSessionId()));

        var reopenedRepository = new SqliteRoomRepository(databasePath);
        var reopenedRoom = reopenedRepository.findByCode(created.roomCode()).orElseThrow();

        assertEquals(created.gameId(), reopenedRoom.gameId());
        assertEquals(List.of("Ana", "Luis"), reopenedRoom.players().stream().map(player -> player.alias()).toList());
        assertEquals(List.of(created.playerSessionId(), joined.playerSessionId()),
                reopenedRoom.players().stream().map(player -> player.playerSessionId()).toList());
        assertEquals(PieceColor.BLACK, reopenedRoom.position().sideToMove());
        assertEquals(move("e2", "e4"), reopenedRoom.moveHistory().getFirst().move());
        assertEquals(currentState.moveHistory().size(), reopenedRoom.moveHistory().size());
        assertEquals(
                currentState.moveHistory().getFirst().positionAfterMove().pieceAt(square("e4")),
                reopenedRoom.moveHistory().getFirst().positionAfterMove().pieceAt(square("e4")));
        assertEquals(currentState.position().pieceAt(square("e4")),
                reopenedRoom.position().pieceAt(square("e4")));
        assertEquals(Optional.of(square("e3")), reopenedRoom.position().enPassantTarget());
        assertEquals(0, reopenedRoom.position().halfmoveClock());
        assertEquals(
                Instant.parse("2026-12-30T12:00:00Z"),
                reopenedRoom.players().getFirst().lastHeartbeatAt());
        assertEquals(Optional.of(Instant.parse("2026-12-30T12:00:00Z")), reopenedRoom.createdAt());
        assertEquals(PieceColor.WHITE, reopenedRoom.pendingDrawOfferFrom().orElseThrow());
        assertEquals(currentState.outcome(), reopenedRoom.outcome());
    }

    @Test
    void persistsDrawAcceptanceAndItsResultCauseAcrossRestart() {
        var databasePath = temporaryDirectory.resolve("accepted-draw.db");
        var repository = new SqliteRoomRepository(databasePath);
        var service = service(repository);
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        var joined = assertInstanceOf(RoomJoined.class, service.joinRoom(created.roomCode(), "Luis"));
        service.offerDraw(created.roomCode(), created.playerSessionId());
        service.respondToDrawOffer(
                created.roomCode(),
                joined.playerSessionId(),
                DrawResponse.ACCEPT);

        var reopenedRoom = new SqliteRoomRepository(databasePath)
                .findByCode(created.roomCode())
                .orElseThrow();

        assertEquals("FINISHED", reopenedRoom.status().name());
        assertEquals("DRAW", reopenedRoom.outcome().result().orElseThrow().name());
        assertEquals("AGREEMENT", reopenedRoom.outcome().cause().orElseThrow().name());
        assertEquals(Optional.of(Instant.parse("2026-12-30T12:00:00Z")), reopenedRoom.finishedAt());
        assertTrue(reopenedRoom.pendingDrawOfferFrom().isEmpty());
    }

    @Test
    void savesOnlyTheFirstRoomForACodeAndListsRoomsInStableOrder() {
        var repository = new SqliteRoomRepository(temporaryDirectory.resolve("unique-rooms.db"));
        var service = service(repository);
        var first = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        var second = assertInstanceOf(RoomCreated.class, service.createRoom("Luis"));

        assertFalse(repository.saveIfAbsent(repository.findByCode(first.roomCode()).orElseThrow()));
        assertEquals(
                List.of(first.roomCode(), second.roomCode()).stream().sorted().toList(),
                repository.findAll().stream().map(room -> room.roomCode()).toList());
    }

    @Test
    void compareAndSetRejectsStaleRoomWithoutOverwritingConcurrentState() {
        var databasePath = temporaryDirectory.resolve("concurrent-rooms.db");
        var repository = new SqliteRoomRepository(databasePath);
        var service = service(repository);
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        service.joinRoom(created.roomCode(), "Luis");
        var staleRoom = repository.findByCode(created.roomCode()).orElseThrow();
        service.playMove(created.roomCode(), created.playerSessionId(), move("e2", "e4"));
        var staleUpdate = staleRoom.offerDraw(PieceColor.WHITE);

        assertFalse(repository.replaceIfUnchanged(staleRoom, staleUpdate));
        var currentRoom = repository.findByCode(created.roomCode()).orElseThrow();
        assertEquals(1, currentRoom.moveHistory().size());
        assertTrue(currentRoom.pendingDrawOfferFrom().isEmpty());
    }

    @Test
    void comparesEquivalentReconstructedSnapshotsWhenReplacingRoom() {
        var databasePath = temporaryDirectory.resolve("snapshot-compare.db");
        var repository = new SqliteRoomRepository(databasePath);
        var service = service(repository);
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        service.joinRoom(created.roomCode(), "Luis");
        var before = repository.findByCode(created.roomCode()).orElseThrow();
        var reopenedSnapshot = new SqliteRoomRepository(databasePath)
                .findByCode(created.roomCode())
                .orElseThrow();
        var updated = before.offerDraw(PieceColor.WHITE);

        assertNotEquals(before, reopenedSnapshot);
        assertTrue(repository.replaceIfUnchanged(reopenedSnapshot, updated));
    }

    @Test
    void reportsMissingRoomAsEmptyAndPreservesOpenRoomAfterRestart() {
        var databasePath = temporaryDirectory.resolve("waiting-room.db");
        var repository = new SqliteRoomRepository(databasePath);
        var created = assertInstanceOf(RoomCreated.class, service(repository).createRoom("Ana"));

        assertTrue(repository.findByCode("Z9Y8X7").isEmpty());
        var reopenedRoom = new SqliteRoomRepository(databasePath)
                .findByCode(created.roomCode())
                .orElseThrow();

        assertEquals("WAITING", reopenedRoom.status().name());
        assertEquals(1, reopenedRoom.players().size());
    }

    @Test
    void preservesCastlingRightsAndHalfmoveClockInCurrentAndHistoricalPositions() {
        var databasePath = temporaryDirectory.resolve("special-position.db");
        var repository = new SqliteRoomRepository(databasePath);
        var initial = BoardPosition.initial();
        var pieces = new HashMap<Square, Piece>();
        for (char file = 'a'; file <= 'h'; file++) {
            for (int rank = 1; rank <= 8; rank++) {
                var square = new Square(file, rank);
                initial.pieceAt(square).ifPresent(piece -> pieces.put(square, piece));
            }
        }
        var position = BoardPosition.reconstruct(
                pieces,
                PieceColor.BLACK,
                EnumSet.allOf(CastlingRight.class),
                square("e3"),
                37);
        var move = move("e2", "e4");
        var history = List.of(new MoveRecord(1, move, position));
        var room = new Room(
                "P4WN82",
                "game-special",
                RoomStatus.PLAYING,
                List.of(
                        new RoomPlayer("Ana", "white-token", PieceColor.WHITE),
                        new RoomPlayer("Luis", "black-token", PieceColor.BLACK)),
                position,
                history,
                GameOutcome.active(),
                Optional.empty(),
                Optional.of(Instant.EPOCH),
                Optional.empty());
        repository.saveIfAbsent(room);

        var reopened = new SqliteRoomRepository(databasePath)
                .findByCode(room.roomCode())
                .orElseThrow();

        assertEquals(37, reopened.position().halfmoveClock());
        assertEquals(Optional.of(square("e3")), reopened.position().enPassantTarget());
        assertEquals(PieceColor.BLACK, reopened.position().sideToMove());
        for (var color : PieceColor.values()) {
            for (var side : CastleSide.values()) {
                assertEquals(
                        room.position().canCastle(color, side),
                        reopened.position().canCastle(color, side));
            }
        }
        assertEquals(37, reopened.moveHistory().getFirst().positionAfterMove().halfmoveClock());
    }

    @Test
    void surfacesCorruptedStoredPayloadInsteadOfReturningMissingRoom() throws Exception {
        var databasePath = temporaryDirectory.resolve("corrupted-room.db");
        var repository = new SqliteRoomRepository(databasePath);
        var created = assertInstanceOf(RoomCreated.class, service(repository).createRoom("Ana"));
        try (var connection = java.sql.DriverManager.getConnection("jdbc:sqlite:" + databasePath);
                var statement = connection.prepareStatement(
                        "UPDATE rooms SET payload = ? WHERE room_code = ?")) {
            statement.setString(1, "not-json");
            statement.setString(2, created.roomCode());
            statement.executeUpdate();
        }

        var failure = org.junit.jupiter.api.Assertions.assertThrows(
                RoomRepositoryException.class,
                () -> repository.findByCode(created.roomCode()));

        assertTrue(failure.getMessage().contains("could not be decoded"));
    }

    @Test
    void reportsDatabaseDirectoryCreationFailure() throws Exception {
        var regularFile = temporaryDirectory.resolve("not-a-directory");
        java.nio.file.Files.createFile(regularFile);

        var failure = org.junit.jupiter.api.Assertions.assertThrows(
                RoomRepositoryException.class,
                () -> new SqliteRoomRepository(regularFile.resolve("rooms.db")));

        assertTrue(failure.getMessage().contains("Could not create SQLite database directory"));
    }

    private RoomService service(RoomRepository repository) {
        return new RoomService(
                repository,
                new SequenceIds(),
                new es.ulpgc.is2.chess.domain.ChessRules(),
                Clock.fixed(Instant.parse("2026-12-30T12:00:00Z"), ZoneOffset.UTC));
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }

    private static final class SequenceIds implements RoomIdGenerator {
        private final ArrayDeque<String> roomCodes = new ArrayDeque<>(List.of("S9QL23", "M4RN76"));
        private int gameCount;
        private int sessionCount;

        @Override
        public String nextRoomCode() {
            return roomCodes.removeFirst();
        }

        @Override
        public String nextGameId() {
            gameCount++;
            return "game-" + gameCount;
        }

        @Override
        public String nextPlayerSessionId() {
            sessionCount++;
            return "session-" + sessionCount;
        }
    }
}
