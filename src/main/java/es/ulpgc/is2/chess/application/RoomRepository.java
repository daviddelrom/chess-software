package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.Room;
import java.util.List;
import java.util.Optional;

public interface RoomRepository {
    boolean saveIfAbsent(Room room);

    Optional<Room> findByCode(String roomCode);

    List<Room> findAll();

    boolean replaceIfUnchanged(Room previous, Room updated);
}
