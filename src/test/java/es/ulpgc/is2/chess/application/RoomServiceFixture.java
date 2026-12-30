package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.ChessRules;
import es.ulpgc.is2.chess.domain.LegalMove;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.Square;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class RoomServiceFixture {
    final FakeRepository repository = new FakeRepository();
    final RoomService service;
    final RoomCreated created;
    final Optional<RoomJoined> joined;

    RoomServiceFixture() {
        this(Clock.systemUTC(), true);
    }

    RoomServiceFixture(Clock clock) {
        this(clock, true);
    }

    RoomServiceFixture(Clock clock, boolean joinRoom) {
        service = new RoomService(
                repository,
                new SequenceRoomIdGenerator(List.of(
                        "T8ST01", "game-1", "white-session", "black-session")),
                new ChessRules(),
                clock);
        created = (RoomCreated) service.createRoom("White");
        joined = joinRoom
                ? Optional.of((RoomJoined) service.joinRoom(created.roomCode(), "Black"))
                : Optional.empty();
    }

    Room storedRoom() {
        return repository.findByCode(created.roomCode()).orElseThrow();
    }

    int storedRoomCount() {
        return repository.findAll().size();
    }

    void forceNextMoveConflict(Move move) {
        repository.forceNextMoveConflict(move);
    }

    private static final class SequenceRoomIdGenerator implements RoomIdGenerator {
        private final ArrayDeque<String> values;

        private SequenceRoomIdGenerator(List<String> values) {
            this.values = new ArrayDeque<>(values);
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

    private static final class FakeRepository implements RoomRepository {
        private final Map<String, Room> rooms = new HashMap<>();
        private Move conflictingMove;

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
            if (conflictingMove != null) {
                var move = conflictingMove;
                conflictingMove = null;
                var validation = new ChessRules().evaluateMove(previous.position(), move);
                var position = ((LegalMove) validation).position();
                var history = new java.util.ArrayList<>(previous.moveHistory());
                history.add(new MoveRecord(history.size() + 1, move, position));
                var outcome = new ChessRules().evaluateOutcome(position, history);
                rooms.put(previous.roomCode(), previous.recordMove(
                        move,
                        position,
                        outcome,
                        previous.createdAt().orElseThrow()));
                return false;
            }
            rooms.put(updated.roomCode(), updated);
            return true;
        }

        private synchronized void forceNextMoveConflict(Move move) {
            conflictingMove = move;
        }
    }
}
