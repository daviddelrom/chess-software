package es.ulpgc.is2.chess.domain;

import java.util.Objects;
import java.util.Optional;

public record Move(Square from, Square to, Optional<PieceType> promotion) {
    public Move {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(promotion, "promotion");
    }

    public Move(Square from, Square to) {
        this(from, to, Optional.empty());
    }

    public Move(Square from, Square to, PieceType promotion) {
        this(from, to, Optional.of(Objects.requireNonNull(promotion, "promotion")));
    }
}
