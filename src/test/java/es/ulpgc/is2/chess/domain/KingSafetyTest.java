package es.ulpgc.is2.chess.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KingSafetyTest {
    private final ChessRules chessRules = new ChessRules();

    @Test
    void initialPositionDoesNotHaveEitherKingInCheck() {
        var position = BoardPosition.initial();

        assertFalse(chessRules.isInCheck(position, PieceColor.WHITE));
        assertFalse(chessRules.isInCheck(position, PieceColor.BLACK));
    }

    @Test
    void detectsRookCheckAndAllowsBlockingIt() {
        var position = positionWithWhiteKingInRookCheck();

        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));

        var result = chessRules.evaluateMove(position, move("d1", "e2"));

        var legalMove = assertInstanceOf(LegalMove.class, result);
        assertFalse(chessRules.isInCheck(legalMove.position(), PieceColor.WHITE));
    }

    @Test
    void allowsCapturingTheCheckingPiece() {
        var position = positionWithWhiteKingInRookCheck()
                .movePiece(move("b1", "c6"))
                .movePiece(move("h7", "h6"));

        var result = chessRules.evaluateMove(position, move("c6", "e7"));

        var legalMove = assertInstanceOf(LegalMove.class, result);
        assertFalse(chessRules.isInCheck(legalMove.position(), PieceColor.WHITE));
    }

    @Test
    void rejectsAMoveThatDoesNotResolveCheck() {
        var position = positionWithWhiteKingInRookCheck();

        var result = chessRules.evaluateMove(position, move("a2", "a3"));

        var illegalMove = assertInstanceOf(IllegalMove.class, result);
        assertEquals(IllegalMoveReason.MOVE_LEAVES_KING_IN_CHECK, illegalMove.reason());
        assertEquals(PieceColor.WHITE, position.sideToMove());
        assertEquals(PieceType.KING, position.pieceAt(square("e1")).orElseThrow().type());
        assertEquals(PieceType.PAWN, position.pieceAt(square("a2")).orElseThrow().type());
        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));
    }

    @Test
    void rejectsMovingTheKingIntoAnAttackedSquare() {
        var position = positionWithWhiteKingInRookCheck();

        assertIllegal(position, "e1", "e2");
    }

    @Test
    void allowsTheKingToMoveOutOfCheck() {
        var position = positionWithWhiteKingInRookCheck()
                .movePiece(move("d1", "d4"))
                .movePiece(move("b7", "b6"));

        var result = chessRules.evaluateMove(position, move("e1", "d1"));

        var legalMove = assertInstanceOf(LegalMove.class, result);
        assertFalse(chessRules.isInCheck(legalMove.position(), PieceColor.WHITE));
    }

    @Test
    void rejectsMovingAPinnedPieceAwayFromTheKingsLine() {
        var position = positionWithWhiteRookPinnedOnTheEFile();

        assertIllegal(position, "e2", "d2");
    }

    @Test
    void treatsThePinnedRooksAttackedSquaresAsUnsafeForTheKing() {
        var position = BoardPosition.initial()
                .movePiece(move("e1", "d5"))
                .movePiece(move("e7", "d6"))
                .movePiece(move("a1", "e1"))
                .movePiece(move("a8", "e7"))
                .movePiece(move("d7", "d4"))
                .movePiece(move("f7", "f6"))
                .movePiece(move("c8", "a6"))
                .movePiece(move("h7", "h6"));

        assertFalse(chessRules.isInCheck(position, PieceColor.WHITE));
        assertIllegal(position, "d5", "e6");
    }

    @Test
    void detectsBishopCheck() {
        var position = BoardPosition.initial()
                .movePiece(move("e1", "e2"))
                .movePiece(move("d7", "d6"))
                .movePiece(move("c8", "g4"));

        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));
    }

    @Test
    void detectsQueenCheck() {
        var position = BoardPosition.initial()
                .movePiece(move("e1", "e4"))
                .movePiece(move("d8", "d4"));

        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));
    }

    @Test
    void detectsKnightCheck() {
        var position = BoardPosition.initial()
                .movePiece(move("e1", "d4"))
                .movePiece(move("b8", "c6"));

        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));
    }

    @Test
    void detectsPawnAttacksDiagonallyButNotStraightAhead() {
        var attackedDiagonally = BoardPosition.initial()
                .movePiece(move("e1", "e4"))
                .movePiece(move("d7", "d5"));
        var directlyAhead = BoardPosition.initial()
                .movePiece(move("e1", "e4"))
                .movePiece(move("e7", "e5"));
        var whitePawnAttacksDiagonally = BoardPosition.initial()
                .movePiece(move("e8", "e5"))
                .movePiece(move("d2", "d4"));
        var whitePawnDoesNotAttackStraightAhead = BoardPosition.initial()
                .movePiece(move("e8", "d5"))
                .movePiece(move("d2", "d4"));

        assertTrue(chessRules.isInCheck(attackedDiagonally, PieceColor.WHITE));
        assertFalse(chessRules.isInCheck(directlyAhead, PieceColor.WHITE));
        assertTrue(chessRules.isInCheck(whitePawnAttacksDiagonally, PieceColor.BLACK));
        assertFalse(chessRules.isInCheck(whitePawnDoesNotAttackStraightAhead, PieceColor.BLACK));
    }

    @Test
    void detectsAnAdjacentEnemyKingAsAnAttack() {
        var position = BoardPosition.initial().movePiece(move("e8", "d2"));

        assertTrue(chessRules.isInCheck(position, PieceColor.WHITE));
    }

    @Test
    void detectsCheckAgainstTheBlackKing() {
        var position = BoardPosition.initial()
                .movePiece(move("e2", "d3"))
                .movePiece(move("e7", "d6"))
                .movePiece(move("a1", "e2"));

        assertTrue(chessRules.isInCheck(position, PieceColor.BLACK));
        assertIllegal(position, "e8", "e7");
    }

    private void assertIllegal(BoardPosition position, String from, String to) {
        var result = chessRules.evaluateMove(position, move(from, to));
        var illegalMove = assertInstanceOf(IllegalMove.class, result);
        assertEquals(
                IllegalMoveReason.MOVE_LEAVES_KING_IN_CHECK,
                illegalMove.reason());
    }

    private BoardPosition positionWithWhiteKingInRookCheck() {
        return BoardPosition.initial()
                .movePiece(move("e2", "d3"))
                .movePiece(move("e7", "d6"))
                .movePiece(move("a8", "e7"))
                .movePiece(move("a7", "a6"));
    }

    private BoardPosition positionWithWhiteRookPinnedOnTheEFile() {
        return BoardPosition.initial()
                .movePiece(move("e2", "d3"))
                .movePiece(move("e7", "d6"))
                .movePiece(move("a8", "e7"))
                .movePiece(move("a1", "e2"))
                .movePiece(move("d2", "c3"))
                .movePiece(move("h7", "h6"));
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }
}
