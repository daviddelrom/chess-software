package es.ulpgc.is2.chess.domain;

import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BoardPositionTest {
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

    @Test
    void initialPositionPlacesAllPiecesOnTheCorrectSquares() {
        var position = BoardPosition.initial();
        var occupiedSquares = 0;

        for (char file = 'a'; file <= 'h'; file++) {
            var fileIndex = file - 'a';
            assertPiece(position, file, 1, PieceColor.WHITE, BACK_RANK[fileIndex]);
            assertPiece(position, file, 2, PieceColor.WHITE, PieceType.PAWN);
            assertPiece(position, file, 7, PieceColor.BLACK, PieceType.PAWN);
            assertPiece(position, file, 8, PieceColor.BLACK, BACK_RANK[fileIndex]);

            for (int rank = 1; rank <= 8; rank++) {
                if (position.pieceAt(new Square(file, rank)).isPresent()) {
                    occupiedSquares++;
                }
            }
        }

        for (char file = 'a'; file <= 'h'; file++) {
            for (int rank = 3; rank <= 6; rank++) {
                assertEquals(
                        Optional.empty(),
                        position.pieceAt(new Square(file, rank)),
                        "Expected an empty square at " + file + rank);
            }
        }

        assertEquals(32, occupiedSquares);
        assertEquals(PieceColor.WHITE, position.sideToMove());
    }

    @Test
    void aMoveReturnsANewPositionAndChangesTheTurn() {
        var position = BoardPosition.initial();
        var nextPosition = position.movePiece(new Move(new Square('e', 2), new Square('e', 4)));

        assertEquals(Optional.of(new Piece(PieceColor.WHITE, PieceType.PAWN)),
                position.pieceAt(new Square('e', 2)));
        assertEquals(Optional.empty(), position.pieceAt(new Square('e', 4)));
        assertEquals(PieceColor.WHITE, position.sideToMove());

        assertEquals(Optional.empty(), nextPosition.pieceAt(new Square('e', 2)));
        assertEquals(Optional.of(new Piece(PieceColor.WHITE, PieceType.PAWN)),
                nextPosition.pieceAt(new Square('e', 4)));
        assertEquals(PieceColor.BLACK, nextPosition.sideToMove());

        var followingPosition = nextPosition.movePiece(
                new Move(new Square('e', 7), new Square('e', 5)));

        assertEquals(Optional.of(new Piece(PieceColor.BLACK, PieceType.PAWN)),
                followingPosition.pieceAt(new Square('e', 5)));
        assertEquals(PieceColor.WHITE, followingPosition.sideToMove());
    }

    @Test
    void movingFromAnEmptySquareIsRejectedWithoutChangingThePosition() {
        var position = BoardPosition.initial();

        assertThrows(IllegalArgumentException.class,
                () -> position.movePiece(new Move(new Square('e', 3), new Square('e', 4))));
        assertEquals(Optional.empty(), position.pieceAt(new Square('e', 3)));
        assertEquals(PieceColor.WHITE, position.sideToMove());
    }

    @Test
    void squareCoordinatesMustStayInsideTheBoard() {
        assertThrows(IllegalArgumentException.class, () -> new Square('i', 1));
        assertThrows(IllegalArgumentException.class, () -> new Square('a', 0));
        assertThrows(IllegalArgumentException.class, () -> new Square('h', 9));
    }

    @Test
    void pieceColorsAlternateInBothDirections() {
        assertEquals(PieceColor.BLACK, PieceColor.WHITE.opposite());
        assertEquals(PieceColor.WHITE, PieceColor.BLACK.opposite());
    }

    private static void assertPiece(
            BoardPosition position,
            char file,
            int rank,
            PieceColor color,
            PieceType type) {
        assertEquals(
                Optional.of(new Piece(color, type)),
                position.pieceAt(new Square(file, rank)),
                "Unexpected piece at " + file + rank);
    }
}
