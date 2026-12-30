package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.Room;
import java.util.List;
import java.util.Optional;

public interface RoomRepository {
    boolean saveIfAbsent(Room room);

    Optional<Room> findByCode(String roomCode);

    default Optional<Room> findByGameId(String gameId) {
        return findAll().stream()
                .filter(room -> room.gameId().equals(gameId))
                .findFirst();
    }

    List<Room> findAll();

    boolean replaceIfUnchanged(Room previous, Room updated);
}
