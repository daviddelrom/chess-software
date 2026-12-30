package es.ulpgc.is2.chess.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class BoardPosition {
    private static final PieceType[] BACK_RANK = {
            PieceType.ROOK,
            PieceType.KNIGHT,
            PieceType.BISHOP,
            PieceType.QUEEN,
            PieceType.KING,
            PieceType.BISHOP,
            PieceType.KNIGHT,
            PieceType.ROOK
    };

    private final Map<Square, Piece> pieces;
    private final PieceColor sideToMove;

    private BoardPosition(Map<Square, Piece> pieces, PieceColor sideToMove) {
        this.pieces = Map.copyOf(pieces);
        this.sideToMove = Objects.requireNonNull(sideToMove, "sideToMove");
    }

    public static BoardPosition initial() {
        var pieces = new HashMap<Square, Piece>();

        for (char file = 'a'; file <= 'h'; file++) {
            var fileIndex = file - 'a';
            pieces.put(new Square(file, 1), new Piece(PieceColor.WHITE, BACK_RANK[fileIndex]));
            pieces.put(new Square(file, 2), new Piece(PieceColor.WHITE, PieceType.PAWN));
            pieces.put(new Square(file, 7), new Piece(PieceColor.BLACK, PieceType.PAWN));
            pieces.put(new Square(file, 8), new Piece(PieceColor.BLACK, BACK_RANK[fileIndex]));
        }

        return new BoardPosition(pieces, PieceColor.WHITE);
    }

    public Optional<Piece> pieceAt(Square square) {
        return Optional.ofNullable(pieces.get(Objects.requireNonNull(square, "square")));
    }

    public PieceColor sideToMove() {
        return sideToMove;
    }

    public BoardPosition movePiece(Move move) {
        Objects.requireNonNull(move, "move");
        var movingPiece = pieces.get(move.from());
        if (movingPiece == null) {
            throw new IllegalArgumentException("No piece at source square " + move.from());
        }

        var updatedPieces = new HashMap<>(pieces);
        updatedPieces.remove(move.from());
        updatedPieces.put(move.to(), movingPiece);
        return new BoardPosition(updatedPieces, sideToMove.opposite());
    }
}
