package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record Piece(PieceColor color, PieceType type) {
    public Piece {
        Objects.requireNonNull(color, "color");
        Objects.requireNonNull(type, "type");
    }
}
