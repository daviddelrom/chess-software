package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record Move(Square from, Square to) {
    public Move {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
    }
}
