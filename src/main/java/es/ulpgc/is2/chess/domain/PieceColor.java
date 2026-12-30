package es.ulpgc.is2.chess.domain;

public enum PieceColor {
    WHITE,
    BLACK;

    public PieceColor opposite() {
        return switch (this) {
            case WHITE -> BLACK;
            case BLACK -> WHITE;
        };
    }
}
