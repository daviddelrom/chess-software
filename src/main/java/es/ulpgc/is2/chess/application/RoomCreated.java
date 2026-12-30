package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.PieceColor;
import java.util.Objects;

public record RoomCreated(
        String roomCode,
        String gameId,
        String playerSessionId,
        PieceColor assignedSide) implements CreateRoomResult {
    public RoomCreated {
        Objects.requireNonNull(roomCode, "roomCode");
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(playerSessionId, "playerSessionId");
        Objects.requireNonNull(assignedSide, "assignedSide");
    }
}
