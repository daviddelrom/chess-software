package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import es.ulpgc.is2.chess.domain.PieceColor;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoomServiceTest {
    @Test
    void createsRoomWithTrimmedAliasAndWhiteSession() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers("Q7K2LM", "game-1", "session-1"));

        var result = service.createRoom("  Ana  ");

        var created = assertInstanceOf(RoomCreated.class, result);
        assertEquals("Q7K2LM", created.roomCode());
        assertEquals("game-1", created.gameId());
        assertEquals("session-1", created.playerSessionId());
        assertEquals(PieceColor.WHITE, created.assignedSide());
        assertEquals("Ana", repository.findByCode("Q7K2LM").orElseThrow().players().getFirst().alias());
        assertEquals(RoomStatus.WAITING, repository.findByCode("Q7K2LM").orElseThrow().status());
    }

    @Test
    void rejectsBlankAndOverlongAliasesWithoutCreatingARoom() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers("Q7K2LM", "game-1", "session-1"));

        var blankAlias = assertInstanceOf(InvalidInput.class, service.createRoom("   "));
        var overlongAlias = assertInstanceOf(InvalidInput.class, service.createRoom("a".repeat(33)));
        assertEquals(InvalidInputReason.ALIAS_REQUIRED, blankAlias.reason());
        assertEquals(InvalidInputReason.ALIAS_TOO_LONG, overlongAlias.reason());
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void acceptsAnAliasAtTheThirtyTwoCharacterLimit() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers(
                "Q7K2LM", "game-1", "session-1",
                "R8M3NP", "game-2", "session-2"));

        assertInstanceOf(RoomCreated.class, service.createRoom("a".repeat(32)));
        var supplementaryCharacter = new String(Character.toChars(0x1F600));
        assertInstanceOf(
                RoomCreated.class,
                service.createRoom(supplementaryCharacter.repeat(32)));
    }

    @Test
    void listsOnlyWaitingRoomsWithOneOpenSeat() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers(
                "Q7K2LM", "game-1", "session-1",
                "R8M3NP", "game-2", "session-2",
                "session-3"));
        var waitingRoom = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        assertInstanceOf(RoomCreated.class, service.createRoom("Luis"));
        service.joinRoom(waitingRoom.roomCode(), "Eva");

        var openRooms = service.listOpenRooms();

        assertEquals(
                List.of(new RoomSummary("R8M3NP", "Luis", 1)),
                openRooms);
    }

    @Test
    void joinsWaitingRoomAsBlackAndClosesItsOpenSeat() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers(
                "Q7K2LM", "game-1", "session-1", "session-2"));
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));

        var result = service.joinRoom(
                " " + created.roomCode().toLowerCase(Locale.ROOT) + " ",
                "  Luis  ");

        var joined = assertInstanceOf(RoomJoined.class, result);
        assertEquals(created.roomCode(), joined.roomCode());
        assertEquals(created.gameId(), joined.gameId());
        assertEquals("session-2", joined.playerSessionId());
        assertEquals(PieceColor.BLACK, joined.assignedSide());
        assertNotEquals(created.playerSessionId(), joined.playerSessionId());

        var room = repository.findByCode(created.roomCode()).orElseThrow();
        assertEquals(RoomStatus.PLAYING, room.status());
        assertEquals(List.of("Ana", "Luis"), room.players().stream().map(RoomPlayer::alias).toList());
        assertTrue(service.listOpenRooms().isEmpty());
    }

    @Test
    void reportsInvalidCodeSeparatelyFromUnknownValidCode() {
        var service = service(new FakeRoomRepository(), identifiers());

        assertInstanceOf(InvalidInput.class, service.joinRoom("bad code", "Luis"));
        assertInstanceOf(RoomNotFound.class, service.joinRoom("Z9Y8X7", "Luis"));
        assertInstanceOf(InvalidInput.class, service.joinRoom("Q7K2LM", "  "));
    }

    @Test
    void reportsRoomFullWhenAThirdPlayerAttemptsToJoin() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers(
                "Q7K2LM", "game-1", "session-1", "session-2", "session-3"));
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        assertInstanceOf(RoomJoined.class, service.joinRoom(created.roomCode(), "Luis"));

        assertInstanceOf(RoomFull.class, service.joinRoom(created.roomCode(), "Eva"));
        assertEquals(2, repository.findByCode(created.roomCode()).orElseThrow().players().size());
    }

    @Test
    void doesNotOverwriteAConcurrentJoin() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers("Q7K2LM", "game-1", "session-1", "session-2"));
        var created = assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));
        repository.forceNextJoinConflict();

        assertInstanceOf(RoomFull.class, service.joinRoom(created.roomCode(), "Luis"));
        var storedRoom = repository.findByCode(created.roomCode()).orElseThrow();
        assertEquals(2, storedRoom.players().size());
        assertEquals("Concurrent", storedRoom.players().getLast().alias());
    }

    @Test
    void retriesRoomCodeCollisionWithoutReplacingExistingRoom() {
        var repository = new FakeRoomRepository();
        var service = service(repository, identifiers(
                "Q7K2LM", "game-1", "session-1",
                "Q7K2LM", "game-discarded", "session-discarded",
                "R8M3NP", "game-2", "session-2"));
        assertInstanceOf(RoomCreated.class, service.createRoom("Ana"));

        var second = assertInstanceOf(RoomCreated.class, service.createRoom("Luis"));

        assertEquals("R8M3NP", second.roomCode());
        assertEquals(2, repository.findAll().size());
        assertEquals("Ana", repository.findByCode("Q7K2LM").orElseThrow().players().getFirst().alias());
    }

    private RoomService service(FakeRoomRepository repository, FakeRoomIds ids) {
        return new RoomService(repository, ids);
    }

    private FakeRoomIds identifiers(String... values) {
        return new FakeRoomIds(values);
    }

    private static final class FakeRoomIds implements RoomIdGenerator {
        private final ArrayDeque<String> values;

        private FakeRoomIds(String... values) {
            this.values = new ArrayDeque<>(List.of(values));
        }

        @Override
        public String nextRoomCode() {
            return nextValue();
        }

        @Override
        public String nextGameId() {
            return nextValue();
        }

        @Override
        public String nextPlayerSessionId() {
            return nextValue();
        }

        private String nextValue() {
            if (values.isEmpty()) {
                throw new AssertionError("No fake identifier configured");
            }
            return values.removeFirst();
        }
    }

    private static final class FakeRoomRepository implements RoomRepository {
        private final Map<String, Room> rooms = new HashMap<>();
        private boolean forceJoinConflict;

        @Override
        public synchronized boolean saveIfAbsent(Room room) {
            if (rooms.containsKey(room.roomCode())) {
                return false;
            }
            rooms.put(room.roomCode(), room);
            return true;
        }

        @Override
        public synchronized Optional<Room> findByCode(String roomCode) {
            return Optional.ofNullable(rooms.get(roomCode));
        }

        @Override
        public synchronized List<Room> findAll() {
            return List.copyOf(rooms.values());
        }

        @Override
        public synchronized boolean replaceIfUnchanged(Room previous, Room updated) {
            if (!previous.equals(rooms.get(previous.roomCode()))) {
                return false;
            }
            if (forceJoinConflict) {
                forceJoinConflict = false;
                var concurrentPlayer = new RoomPlayer("Concurrent", "concurrent-session", PieceColor.BLACK);
                rooms.put(previous.roomCode(), previous.join(concurrentPlayer));
                return false;
            }
            rooms.put(updated.roomCode(), updated);
            return true;
        }

        private synchronized void forceNextJoinConflict() {
            forceJoinConflict = true;
        }
    }
}
