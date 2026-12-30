package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record LegalMove(BoardPosition position) implements MoveValidation {
    public LegalMove {
        Objects.requireNonNull(position, "position");
    }
}
