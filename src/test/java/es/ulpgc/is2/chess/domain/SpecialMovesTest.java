package es.ulpgc.is2.chess.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpecialMovesTest {
    private final ChessRules chessRules = new ChessRules();

    @Test
    void initialPositionHasAllCastlingRightsAndNoEnPassantTarget() {
        var position = BoardPosition.initial();

        assertTrue(position.canCastle(PieceColor.WHITE, CastleSide.KING_SIDE));
        assertTrue(position.canCastle(PieceColor.WHITE, CastleSide.QUEEN_SIDE));
        assertTrue(position.canCastle(PieceColor.BLACK, CastleSide.KING_SIDE));
        assertTrue(position.canCastle(PieceColor.BLACK, CastleSide.QUEEN_SIDE));
        assertTrue(position.enPassantTarget().isEmpty());
    }

    @Test
    void whiteCanCastleKingsideAndMovesTheRook() {
        var position = whiteKingsideCastleReady();

        var result = chessRules.evaluateMove(position, move("e1", "g1"));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "g1", PieceColor.WHITE, PieceType.KING);
        assertPiece(nextPosition, "f1", PieceColor.WHITE, PieceType.ROOK);
        assertEmpty(nextPosition, "e1");
        assertEmpty(nextPosition, "h1");
        assertFalse(nextPosition.canCastle(PieceColor.WHITE, CastleSide.KING_SIDE));
        assertFalse(nextPosition.canCastle(PieceColor.WHITE, CastleSide.QUEEN_SIDE));
    }

    @Test
    void whiteCanCastleQueensideAndMovesTheRook() {
        var position = whiteQueensideCastleReady();

        var result = chessRules.evaluateMove(position, move("e1", "c1"));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "c1", PieceColor.WHITE, PieceType.KING);
        assertPiece(nextPosition, "d1", PieceColor.WHITE, PieceType.ROOK);
        assertEmpty(nextPosition, "e1");
        assertEmpty(nextPosition, "a1");
    }

    @Test
    void blackCanCastleKingsideAndQueenside() {
        var kingsidePosition = blackKingsideCastleReady();
        var queensidePosition = blackQueensideCastleReady();

        var kingsideResult = chessRules.evaluateMove(kingsidePosition, move("e8", "g8"));
        var queensideResult = chessRules.evaluateMove(queensidePosition, move("e8", "c8"));

        var kingsideNextPosition = assertInstanceOf(LegalMove.class, kingsideResult).position();
        assertPiece(kingsideNextPosition, "g8", PieceColor.BLACK, PieceType.KING);
        assertPiece(kingsideNextPosition, "f8", PieceColor.BLACK, PieceType.ROOK);

        var queensideNextPosition = assertInstanceOf(LegalMove.class, queensideResult).position();
        assertPiece(queensideNextPosition, "c8", PieceColor.BLACK, PieceType.KING);
        assertPiece(queensideNextPosition, "d8", PieceColor.BLACK, PieceType.ROOK);
    }

    @Test
    void cannotCastleWhileInCheck() {
        var position = whiteKingsideCastleReadyWhileInCheck();

        assertIllegal(position, "e1", "g1", IllegalMoveReason.CASTLING_NOT_ALLOWED);
    }

    @Test
    void cannotCastleThroughAnAttackedSquare() {
        var position = whiteKingsideCastleTransitAttacked();

        assertIllegal(position, "e1", "g1", IllegalMoveReason.CASTLING_NOT_ALLOWED);
    }

    @Test
    void cannotCastleIntoCheck() {
        var position = whiteKingsideCastleDestinationAttacked();

        assertIllegal(position, "e1", "g1", IllegalMoveReason.MOVE_LEAVES_KING_IN_CHECK);
    }

    @Test
    void castlingIsUnavailableWhenSquaresAreBlocked() {
        assertIllegal(
                BoardPosition.initial(),
                "e1",
                "g1",
                IllegalMoveReason.DESTINATION_OCCUPIED_BY_OWN_PIECE);
    }

    @Test
    void movingTheKingAndReturningDoesNotRestoreCastlingRights() {
        var position = play(
                whiteKingsideCastleReady(),
                move("e1", "f1"),
                move("b6", "b5"),
                move("f1", "e1"),
                move("a5", "a4"));

        assertFalse(position.canCastle(PieceColor.WHITE, CastleSide.KING_SIDE));
        assertFalse(position.canCastle(PieceColor.WHITE, CastleSide.QUEEN_SIDE));
        assertIllegal(position, "e1", "g1", IllegalMoveReason.CASTLING_NOT_ALLOWED);
    }

    @Test
    void movingTheRookAwayAndReturningDoesNotRestoreItsCastlingRight() {
        var position = play(
                BoardPosition.initial(),
                move("h2", "h3"),
                move("a7", "a6"),
                move("h1", "h2"),
                move("a6", "a5"),
                move("h2", "h1"),
                move("a5", "a4"),
                move("g1", "f3"),
                move("b7", "b6"),
                move("e2", "e3"),
                move("b6", "b5"),
                move("f1", "c4"),
                move("g7", "g6"));

        assertFalse(position.canCastle(PieceColor.WHITE, CastleSide.KING_SIDE));
        assertTrue(position.canCastle(PieceColor.WHITE, CastleSide.QUEEN_SIDE));
        assertIllegal(position, "e1", "g1", IllegalMoveReason.CASTLING_NOT_ALLOWED);
    }

    @Test
    void capturingARookOnItsHomeSquareRevokesItsCastlingRight() {
        var position = BoardPosition.initial()
                .movePiece(move("a8", "h1"));

        assertFalse(position.canCastle(PieceColor.WHITE, CastleSide.KING_SIDE));
        assertTrue(position.canCastle(PieceColor.WHITE, CastleSide.QUEEN_SIDE));
    }

    @Test
    void doublePawnAdvanceSetsTheEnPassantTargetForOnePly() {
        var position = play(
                BoardPosition.initial(),
                move("e2", "e4"));

        assertEquals(square("e3"), position.enPassantTarget().orElseThrow());

        var nextPosition = play(position, move("a7", "a6"));
        assertTrue(nextPosition.enPassantTarget().isEmpty());
    }

    @Test
    void whiteCanCaptureEnPassantAndTheCapturedPawnIsRemoved() {
        var position = play(
                BoardPosition.initial(),
                move("e2", "e4"),
                move("a7", "a6"),
                move("e4", "e5"),
                move("d7", "d5"));

        var result = chessRules.evaluateMove(position, move("e5", "d6"));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "d6", PieceColor.WHITE, PieceType.PAWN);
        assertEmpty(nextPosition, "d5");
        assertEmpty(nextPosition, "e5");
        assertTrue(nextPosition.enPassantTarget().isEmpty());
    }

    @Test
    void blackCanCaptureEnPassant() {
        var position = play(
                BoardPosition.initial(),
                move("a2", "a3"),
                move("d7", "d5"),
                move("a3", "a4"),
                move("d5", "d4"),
                move("e2", "e4"));

        var result = chessRules.evaluateMove(position, move("d4", "e3"));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "e3", PieceColor.BLACK, PieceType.PAWN);
        assertEmpty(nextPosition, "e4");
    }

    @Test
    void enPassantOpportunityExpiresAfterOneOpponentMove() {
        var position = play(
                BoardPosition.initial(),
                move("e2", "e4"),
                move("a7", "a6"),
                move("e4", "e5"),
                move("d7", "d5"),
                move("a2", "a3"),
                move("a6", "a5"));

        assertIllegal(position, "e5", "d6", IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    @Test
    void enPassantIsRejectedWhenItWouldExposeTheMovingKing() {
        var position = enPassantThatWouldExposeWhiteKing();

        assertIllegal(position, "g5", "f6", IllegalMoveReason.MOVE_LEAVES_KING_IN_CHECK);
    }

    @Test
    void promotionRequiresAChoiceOfQueenRookBishopOrKnight() {
        for (var promotionType : new PieceType[] {
                PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT
        }) {
            var result = chessRules.evaluateMove(
                    whitePawnReadyToPromote(),
                    move("c7", "d8", promotionType));

            var nextPosition = assertInstanceOf(LegalMove.class, result).position();
            assertPiece(nextPosition, "d8", PieceColor.WHITE, promotionType);
        }
    }

    @Test
    void promotionChoiceIsRequiredOnTheLastRank() {
        assertIllegal(
                whitePawnReadyToPromote(),
                move("c7", "d8"),
                IllegalMoveReason.SPECIAL_MOVE_REQUIRED);
    }

    @Test
    void promotionCannotChooseAKingOrPawn() {
        var position = whitePawnReadyToPromote();

        assertIllegal(position, move("c7", "d8", PieceType.KING), IllegalMoveReason.INVALID_PROMOTION_PIECE);
        assertIllegal(position, move("c7", "d8", PieceType.PAWN), IllegalMoveReason.INVALID_PROMOTION_PIECE);
    }

    @Test
    void promotionCanCaptureOnTheLastRank() {
        var position = whitePawnReadyToCapturePromoting();

        var result = chessRules.evaluateMove(
                position,
                move("c7", "d8", PieceType.KNIGHT));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "d8", PieceColor.WHITE, PieceType.KNIGHT);
        assertEmpty(nextPosition, "c7");
    }

    @Test
    void whiteCanPromoteByAdvancingIntoAnEmptyLastRankSquare() {
        var position = BoardPosition.initial()
                .movePiece(move("a7", "a6"))
                .movePiece(move("a8", "a7"))
                .movePiece(move("a2", "a7"))
                .movePiece(move("h7", "h6"));

        var result = chessRules.evaluateMove(
                position,
                move("a7", "a8", PieceType.QUEEN));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "a8", PieceColor.WHITE, PieceType.QUEEN);
        assertEmpty(nextPosition, "a7");
    }

    @Test
    void blackCanPromoteByCapturingOnTheLastRank() {
        var position = BoardPosition.initial()
                .movePiece(move("c2", "c3"))
                .movePiece(move("c7", "c2"))
                .movePiece(move("a2", "a3"));

        var result = chessRules.evaluateMove(
                position,
                move("c2", "d1", PieceType.ROOK));

        var nextPosition = assertInstanceOf(LegalMove.class, result).position();
        assertPiece(nextPosition, "d1", PieceColor.BLACK, PieceType.ROOK);
        assertEmpty(nextPosition, "c2");
    }

    @Test
    void promotionChoiceIsRejectedBeforeTheLastRank() {
        assertIllegal(
                BoardPosition.initial(),
                move("e2", "e3", PieceType.QUEEN),
                IllegalMoveReason.PROMOTION_NOT_ALLOWED);
    }

    private BoardPosition whiteKingsideCastleReady() {
        return play(
                BoardPosition.initial(),
                move("g1", "f3"),
                move("a7", "a6"),
                move("e2", "e3"),
                move("a6", "a5"),
                move("f1", "c4"),
                move("b7", "b6"));
    }

    private BoardPosition whiteKingsideCastleReadyWhileInCheck() {
        return play(
                BoardPosition.initial(),
                move("g1", "f3"),
                move("e7", "e6"),
                move("e2", "e3"),
                move("d7", "d5"),
                move("f1", "c4"),
                move("f8", "e7"),
                move("d2", "d3"),
                move("e7", "b4"));
    }

    private BoardPosition whiteKingsideCastleTransitAttacked() {
        return play(
                BoardPosition.initial(),
                move("g1", "f3"),
                move("d7", "d6"),
                move("e2", "e3"),
                move("c8", "f5"),
                move("f1", "c4"),
                move("f5", "h3"),
                move("g2", "g3"),
                move("a7", "a6"));
    }

    private BoardPosition whiteKingsideCastleDestinationAttacked() {
        return play(
                BoardPosition.initial(),
                move("g1", "f3"),
                move("g8", "f6"),
                move("g2", "g3"),
                move("h7", "h5"),
                move("g3", "g4"),
                move("f6", "d5"),
                move("g4", "h5"),
                move("g7", "g6"),
                move("f3", "h4"),
                move("a7", "a6"),
                move("f2", "f4"),
                move("a6", "a5"),
                move("f4", "f5"),
                move("g6", "f5"),
                move("e2", "e3"),
                move("a5", "a4"),
                move("f1", "c4"),
                move("h8", "g8"));
    }

    private BoardPosition whiteQueensideCastleReady() {
        return play(
                BoardPosition.initial(),
                move("b1", "c3"),
                move("a7", "a6"),
                move("d2", "d3"),
                move("a6", "a5"),
                move("c1", "d2"),
                move("b7", "b6"),
                move("e2", "e3"),
                move("h7", "h6"),
                move("d1", "e2"),
                move("b6", "b5"));
    }

    private BoardPosition blackKingsideCastleReady() {
        return play(
                BoardPosition.initial(),
                move("a2", "a3"),
                move("g8", "f6"),
                move("b2", "b3"),
                move("e7", "e6"),
                move("c2", "c3"),
                move("f8", "c5"),
                move("d2", "d3"));
    }

    private BoardPosition blackQueensideCastleReady() {
        return play(
                BoardPosition.initial(),
                move("a2", "a3"),
                move("b8", "c6"),
                move("b2", "b3"),
                move("d7", "d6"),
                move("c2", "c3"),
                move("c8", "d7"),
                move("d2", "d3"),
                move("d7", "e6"),
                move("e2", "e3"),
                move("d8", "d7"),
                move("h2", "h3"));
    }

    private BoardPosition whitePawnReadyToPromote() {
        return play(
                BoardPosition.initial(),
                move("d2", "d4"),
                move("c7", "c6"),
                move("d4", "d5"),
                move("a7", "a6"),
                move("d5", "c6"),
                move("a6", "a5"),
                move("c6", "c7"),
                move("b7", "b6"));
    }

    private BoardPosition whitePawnReadyToCapturePromoting() {
        return whitePawnReadyToPromote();
    }

    private BoardPosition enPassantThatWouldExposeWhiteKing() {
        return play(
                BoardPosition.initial(),
                move("e2", "e4"),
                move("a7", "a6"),
                move("e1", "e2"),
                move("a6", "a5"),
                move("g2", "g4"),
                move("a5", "a4"),
                move("g4", "g5"),
                move("a8", "a6"),
                move("e2", "f3"),
                move("a6", "a5"),
                move("f3", "g4"),
                move("b7", "b6"),
                move("g4", "h5"),
                move("f7", "f5"));
    }

    private BoardPosition play(BoardPosition position, Move... moves) {
        var currentPosition = position;
        for (var move : moves) {
            var result = chessRules.evaluateMove(currentPosition, move);
            currentPosition = assertInstanceOf(
                    LegalMove.class,
                    result,
                    "Expected legal move " + move + " but got " + result).position();
        }
        return currentPosition;
    }

    private void assertIllegal(BoardPosition position, String from, String to, IllegalMoveReason reason) {
        assertIllegal(position, move(from, to), reason);
    }

    private void assertIllegal(BoardPosition position, Move move, IllegalMoveReason reason) {
        var result = chessRules.evaluateMove(position, move);
        var illegalMove = assertInstanceOf(IllegalMove.class, result);
        assertEquals(reason, illegalMove.reason());
    }

    private static void assertPiece(
            BoardPosition position,
            String square,
            PieceColor color,
            PieceType type) {
        assertEquals(
                new Piece(color, type),
                position.pieceAt(square(square)).orElseThrow());
    }

    private static void assertEmpty(BoardPosition position, String square) {
        assertTrue(position.pieceAt(square(square)).isEmpty(), "Expected " + square + " to be empty");
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Move move(String from, String to, PieceType promotion) {
        return new Move(square(from), square(to), promotion);
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }
}
