package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.GameOutcome;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.PieceColor;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RoomState(
        String roomCode,
        String gameId,
        BoardPosition position,
        PieceColor sideToMove,
        List<MoveRecord> moveHistory,
        GameOutcome outcome,
        Optional<PieceColor> pendingDrawOfferFrom) implements RoomOperationResult {
    public RoomState {
        Objects.requireNonNull(roomCode, "roomCode");
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(sideToMove, "sideToMove");
        moveHistory = List.copyOf(Objects.requireNonNull(moveHistory, "moveHistory"));
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(pendingDrawOfferFrom, "pendingDrawOfferFrom");
    }

    static RoomState from(es.ulpgc.is2.chess.domain.Room room) {
        return new RoomState(
                room.roomCode(),
                room.gameId(),
                room.position(),
                room.position().sideToMove(),
                room.moveHistory(),
                room.outcome(),
                room.pendingDrawOfferFrom());
    }
}
