package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.IllegalMoveReason;
import java.util.Objects;

public record InvalidMove(IllegalMoveReason reason) implements RoomOperationResult {
    public InvalidMove {
        Objects.requireNonNull(reason, "reason");
    }
}
