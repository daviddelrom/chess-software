package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record MoveRecord(int ply, Move move, BoardPosition positionAfterMove) {
    public MoveRecord {
        if (ply < 1) {
            throw new IllegalArgumentException("Ply must be positive");
        }
        Objects.requireNonNull(move, "move");
        Objects.requireNonNull(positionAfterMove, "positionAfterMove");
    }
}
