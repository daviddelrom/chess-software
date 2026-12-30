package es.ulpgc.is2.chess.domain;

public record Square(char file, int rank) {
    public Square {
        if (file < 'a' || file > 'h') {
            throw new IllegalArgumentException("File must be between a and h");
        }
        if (rank < 1 || rank > 8) {
            throw new IllegalArgumentException("Rank must be between 1 and 8");
        }
    }
}
