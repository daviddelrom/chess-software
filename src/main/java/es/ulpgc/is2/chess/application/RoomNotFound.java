package es.ulpgc.is2.chess.application;

import java.util.Objects;

public record RoomNotFound(String roomCode) implements JoinRoomResult {
    public RoomNotFound {
        Objects.requireNonNull(roomCode, "roomCode");
    }
}
