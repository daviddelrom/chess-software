package es.ulpgc.is2.chess.domain;

import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class ChessRulesTest {
    private final ChessRules chessRules = new ChessRules();

    @Test
    void knightCanJumpOverSurroundingPieces() {
        var result = chessRules.evaluateMove(
                BoardPosition.initial(), move("b1", "c3"));

        assertInstanceOf(LegalMove.class, result);
        var nextPosition = ((LegalMove) result).position();
        assertEquals(PieceType.KNIGHT, nextPosition.pieceAt(square("c3")).orElseThrow().type());
    }

    @Test
    void knightCannotMoveAlongAStraightLine() {
        assertIllegal(BoardPosition.initial(), "b1", "b3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void rookCannotJumpOverAPawn() {
        assertIllegal(BoardPosition.initial(), "a1", "a4", IllegalMoveReason.PATH_BLOCKED);
    }

    @Test
    void rookCanMoveAlongAnOpenFile() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("a2", "a4"),
                move("h7", "h6"));

        assertLegal(position, "a1", "a3");
    }

    @Test
    void rookCanCaptureAnOpponentPieceAfterItsPathIsCleared() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("a2", "a4"),
                move("b7", "b5"),
                move("a4", "b5"),
                move("a7", "a6"));

        var result = chessRules.evaluateMove(position, move("a1", "a6"));

        assertInstanceOf(LegalMove.class, result);
        var nextPosition = ((LegalMove) result).position();
        assertEquals(
                new Piece(PieceColor.WHITE, PieceType.ROOK),
                nextPosition.pieceAt(square("a6")).orElseThrow());
        assertEquals(Optional.empty(), nextPosition.pieceAt(square("a1")));
    }

    @Test
    void bishopCannotJumpOverAPawn() {
        assertIllegal(BoardPosition.initial(), "c1", "h6", IllegalMoveReason.PATH_BLOCKED);
    }

    @Test
    void bishopCanMoveDiagonallyAfterItsPathIsCleared() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("d2", "d3"),
                move("a7", "a6"));

        assertLegal(position, "c1", "g5");
    }

    @Test
    void bishopCannotMoveOrthogonally() {
        assertIllegal(BoardPosition.initial(), "c1", "c4", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void queenCannotJumpOverAPawn() {
        assertIllegal(BoardPosition.initial(), "d1", "d4", IllegalMoveReason.PATH_BLOCKED);
    }

    @Test
    void queenCanMoveDiagonallyAndAlongAnOpenFile() {
        var diagonalPosition = positionAfter(
                BoardPosition.initial(),
                move("e2", "e4"),
                move("a7", "a6"));
        assertLegal(diagonalPosition, "d1", "h5");

        var filePosition = positionAfter(
                BoardPosition.initial(),
                move("d2", "d4"),
                move("a7", "a6"));
        assertLegal(filePosition, "d1", "d3");
    }

    @Test
    void queenCannotMoveLikeAKnight() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("d2", "d4"),
                move("a7", "a6"));

        assertIllegal(position, "d1", "e3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void kingCanMoveOneSquareAfterTheDestinationIsCleared() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("d2", "d3"),
                move("a7", "a6"));

        assertLegal(position, "e1", "d2");
    }

    @Test
    void kingCannotMoveMoreThanOneSquare() {
        assertIllegal(BoardPosition.initial(), "e1", "e3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCanAdvanceOneOrTwoSquaresFromItsStartingRank() {
        assertLegal(BoardPosition.initial(), "e2", "e3");
        assertLegal(BoardPosition.initial(), "e2", "e4");
    }

    @Test
    void pawnCannotJumpOverAPieceOnItsTwoSquareAdvance() {
        var position = BoardPosition.initial()
                .movePiece(move("f8", "e3"))
                .movePiece(move("g8", "f6"));

        assertIllegal(position, "e2", "e4", IllegalMoveReason.PATH_BLOCKED);
    }

    @Test
    void pawnCannotAdvanceThreeSquares() {
        assertIllegal(BoardPosition.initial(), "e2", "e5", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCannotAdvanceTwoSquaresAfterItHasMoved() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("e2", "e3"),
                move("d7", "d6"));

        assertIllegal(position, "e3", "e5", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCannotMoveBackwardsOrSideways() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("e2", "e3"),
                move("d7", "d6"));

        assertIllegal(position, "e3", "e2", IllegalMoveReason.ILLEGAL_MOVEMENT);
        assertIllegal(position, "e3", "f3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCannotCaptureDiagonallyWithoutAnOpponentPiece() {
        assertIllegal(BoardPosition.initial(), "e2", "d3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCannotCaptureAnOpponentPieceByMovingStraightForward() {
        var position = BoardPosition.initial()
                .movePiece(move("a7", "e3"))
                .movePiece(move("h7", "h6"));

        assertIllegal(position, "e2", "e3", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void pawnCanCaptureAnOpponentPieceDiagonally() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("e2", "e4"),
                move("d7", "d5"));

        var result = chessRules.evaluateMove(position, move("e4", "d5"));

        assertInstanceOf(LegalMove.class, result);
        var nextPosition = ((LegalMove) result).position();
        assertEquals(PieceColor.WHITE, nextPosition.pieceAt(square("d5")).orElseThrow().color());
        assertEquals(Optional.empty(), nextPosition.pieceAt(square("d7")));
    }

    @Test
    void blackPawnCanAdvanceInTheOppositeDirection() {
        var position = positionAfter(
                BoardPosition.initial(),
                move("e2", "e4"));

        assertLegal(position, "e7", "e5");
    }

    @Test
    void rejectsMovingOutOfTurn() {
        assertIllegal(BoardPosition.initial(), "e7", "e5", IllegalMoveReason.WRONG_SIDE_TO_MOVE);
    }

    @Test
    void rejectsMovingFromAnEmptySquare() {
        assertIllegal(BoardPosition.initial(), "e3", "e4", IllegalMoveReason.NO_PIECE_AT_SOURCE);
    }

    @Test
    void rejectsMovingToTheSameSquare() {
        assertIllegal(BoardPosition.initial(), "e2", "e2", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void rejectsLandingOnAFriendlyPiece() {
        assertIllegal(
                BoardPosition.initial(),
                "b1",
                "d2",
                IllegalMoveReason.DESTINATION_OCCUPIED_BY_OWN_PIECE);
    }

    @Test
    void rejectsCapturingTheOpponentKing() {
        var position = BoardPosition.initial()
                .movePiece(move("a2", "a4"))
                .movePiece(move("e8", "a6"))
                .movePiece(move("a4", "b5"))
                .movePiece(move("h7", "h6"));

        assertIllegal(position, "a1", "a6", IllegalMoveReason.KING_CAPTURE_NOT_ALLOWED);
    }

    @Test
    void illegalMoveDoesNotChangeTheOriginalPosition() {
        var position = BoardPosition.initial();

        assertIllegal(position, "a1", "a4", IllegalMoveReason.PATH_BLOCKED);

        assertEquals(PieceType.ROOK, position.pieceAt(square("a1")).orElseThrow().type());
        assertEquals(PieceType.PAWN, position.pieceAt(square("a2")).orElseThrow().type());
        assertEquals(PieceColor.WHITE, position.sideToMove());
    }

    private void assertLegal(BoardPosition position, String from, String to) {
        var result = chessRules.evaluateMove(position, move(from, to));
        assertInstanceOf(LegalMove.class, result, from + " to " + to + " should be legal");
    }

    private void assertIllegal(
            BoardPosition position,
            String from,
            String to,
            IllegalMoveReason expectedReason) {
        var result = chessRules.evaluateMove(position, move(from, to));
        var illegalMove = assertInstanceOf(IllegalMove.class, result);
        assertEquals(expectedReason, illegalMove.reason());
    }

    private BoardPosition positionAfter(BoardPosition position, Move... moves) {
        var currentPosition = position;
        for (var move : moves) {
            var result = chessRules.evaluateMove(currentPosition, move);
            currentPosition = assertInstanceOf(LegalMove.class, result).position();
        }
        return currentPosition;
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }
}
