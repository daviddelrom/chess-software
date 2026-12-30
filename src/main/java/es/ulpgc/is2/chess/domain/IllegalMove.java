package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record IllegalMove(IllegalMoveReason reason) implements MoveValidation {
    public IllegalMove {
        Objects.requireNonNull(reason, "reason");
    }
}
