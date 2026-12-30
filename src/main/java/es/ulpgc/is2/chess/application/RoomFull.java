package es.ulpgc.is2.chess.application;

import java.util.Objects;

public record RoomFull(String roomCode) implements JoinRoomResult {
    public RoomFull {
        Objects.requireNonNull(roomCode, "roomCode");
    }
}
