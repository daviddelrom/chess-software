package es.ulpgc.is2.chess.domain;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameOutcomeTest {
    private final ChessRules chessRules = new ChessRules();

    @Test
    void detectsCheckmateAndNamesTheWinningSide() {
        var position = position(
                PieceColor.BLACK,
                piece("a8", PieceColor.BLACK, PieceType.KING),
                piece("c6", PieceColor.WHITE, PieceType.KING),
                piece("b7", PieceColor.WHITE, PieceType.QUEEN));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.WHITE_WINS,
                GameOutcomeCause.CHECKMATE);
    }

    @Test
    void detectsCheckmateWithBlackAsTheWinner() {
        var position = position(
                PieceColor.WHITE,
                piece("h1", PieceColor.WHITE, PieceType.KING),
                piece("f3", PieceColor.BLACK, PieceType.KING),
                piece("g2", PieceColor.BLACK, PieceType.QUEEN));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.BLACK_WINS,
                GameOutcomeCause.CHECKMATE);
    }

    @Test
    void detectsStalemateAsAnAutomaticDraw() {
        var position = position(
                PieceColor.BLACK,
                piece("a8", PieceColor.BLACK, PieceType.KING),
                piece("c6", PieceColor.WHITE, PieceType.KING),
                piece("c7", PieceColor.WHITE, PieceType.QUEEN));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.STALEMATE);
    }

    @Test
    void detectsDeadPositionWithKingsOnly() {
        var position = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.DEAD_POSITION);
    }

    @Test
    void detectsDeadPositionWithOneKnightOrBishop() {
        var oneKnight = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c3", PieceColor.WHITE, PieceType.KNIGHT));
        var oneBishop = position(
                PieceColor.BLACK,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c3", PieceColor.BLACK, PieceType.BISHOP));

        assertOutcome(oneKnight, List.of(), GameStatus.FINISHED,
                GameResult.DRAW, GameOutcomeCause.DEAD_POSITION);
        assertOutcome(oneBishop, List.of(), GameStatus.FINISHED,
                GameResult.DRAW, GameOutcomeCause.DEAD_POSITION);
    }

    @Test
    void detectsDeadPositionWhenAllRemainingBishopsAreOnTheSameSquareColor() {
        var position = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c1", PieceColor.WHITE, PieceType.BISHOP),
                piece("e3", PieceColor.BLACK, PieceType.BISHOP));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.DEAD_POSITION);
    }

    @Test
    void detectsDeadPositionWithTwoKnightsAgainstALoneKing() {
        var position = position(
                PieceColor.BLACK,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c3", PieceColor.WHITE, PieceType.KNIGHT),
                piece("e3", PieceColor.WHITE, PieceType.KNIGHT));

        assertOutcome(
                position,
                List.of(),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.DEAD_POSITION);
    }

    @Test
    void doesNotCallOppositeColoredBishopsADeadPosition() {
        var position = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c1", PieceColor.WHITE, PieceType.BISHOP),
                piece("e4", PieceColor.BLACK, PieceType.BISHOP));

        assertOutcome(
                position,
                List.of(),
                GameStatus.ACTIVE,
                null,
                null);
    }

    @Test
    void doesNotCallPositionWithRookOrMultipleDifferentMinorsDead() {
        var rookPosition = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("a2", PieceColor.WHITE, PieceType.ROOK));
        var bishopKnightPosition = position(
                PieceColor.WHITE,
                piece("a1", PieceColor.WHITE, PieceType.KING),
                piece("h8", PieceColor.BLACK, PieceType.KING),
                piece("c1", PieceColor.WHITE, PieceType.BISHOP),
                piece("c3", PieceColor.WHITE, PieceType.KNIGHT));

        assertOutcome(rookPosition, List.of(), GameStatus.ACTIVE, null, null);
        assertOutcome(bishopKnightPosition, List.of(), GameStatus.ACTIVE, null, null);
    }

    @Test
    void fivefoldRepetitionEndsTheGameAutomatically() {
        var history = repeatedKnightCycle(16);
        var currentPosition = history.get(history.size() - 1).positionAfterMove();

        assertOutcome(
                currentPosition,
                history,
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.FIVEFOLD_REPETITION);
    }

    @Test
    void fourOccurrencesAreNotEnoughForAutomaticRepetitionDraw() {
        var history = repeatedKnightCycle(12);
        var currentPosition = history.get(history.size() - 1).positionAfterMove();

        assertOutcome(currentPosition, history, GameStatus.ACTIVE, null, null);
    }

    @Test
    void repetitionRequiresTheSameSideToMove() {
        var initial = BoardPosition.initial();
        var samePiecesWithBlackToMove = BoardPosition.restore(
                initial.pieces(),
                PieceColor.BLACK,
                initial.castlingRights(),
                null,
                0);
        var history = repeatedSnapshotRecords(samePiecesWithBlackToMove, 4);

        assertOutcome(initial, history, GameStatus.ACTIVE, null, null);
    }

    @Test
    void repetitionRequiresTheSameCastlingRights() {
        var initial = BoardPosition.initial();
        var withoutCastlingRights = BoardPosition.restore(
                initial.pieces(),
                initial.sideToMove(),
                EnumSet.noneOf(CastlingRight.class),
                null,
                0);
        var history = repeatedSnapshotRecords(withoutCastlingRights, 4);

        assertOutcome(initial, history, GameStatus.ACTIVE, null, null);
    }

    @Test
    void repetitionDistinguishesALegalEnPassantCapture() {
        var pieces = Map.of(
                square("a1"), new Piece(PieceColor.WHITE, PieceType.KING),
                square("h8"), new Piece(PieceColor.BLACK, PieceType.KING),
                square("e5"), new Piece(PieceColor.WHITE, PieceType.PAWN),
                square("d5"), new Piece(PieceColor.BLACK, PieceType.PAWN));
        var withoutEnPassant = BoardPosition.restore(
                pieces,
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                null,
                0);
        var withEnPassant = BoardPosition.restore(
                pieces,
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                square("d6"),
                0);

        assertOutcome(
                withEnPassant,
                repeatedSnapshotRecords(withoutEnPassant, 4),
                GameStatus.ACTIVE,
                null,
                null);
    }

    @Test
    void unavailableEnPassantCaptureDoesNotChangeTheRepetitionPosition() {
        var pieces = Map.of(
                square("e1"), new Piece(PieceColor.WHITE, PieceType.KING),
                square("a8"), new Piece(PieceColor.BLACK, PieceType.KING),
                square("e8"), new Piece(PieceColor.BLACK, PieceType.ROOK),
                square("e5"), new Piece(PieceColor.WHITE, PieceType.PAWN),
                square("d5"), new Piece(PieceColor.BLACK, PieceType.PAWN));
        var withoutEnPassant = BoardPosition.restore(
                pieces,
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                null,
                0);
        var withPinnedEnPassant = BoardPosition.restore(
                pieces,
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                square("d6"),
                0);

        assertFalse(chessRules.isInCheck(withPinnedEnPassant, PieceColor.WHITE));
        assertInstanceOf(
                IllegalMove.class,
                chessRules.evaluateMove(withPinnedEnPassant, move("e5", "d6")));
        assertOutcome(
                withPinnedEnPassant,
                repeatedSnapshotRecords(withoutEnPassant, 4),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.FIVEFOLD_REPETITION);
    }

    @Test
    void seventyFiveMoveRuleRequiresOneHundredFiftyHalfMoves() {
        var at149 = positionWithHalfmoveClock(149);
        var at150 = positionWithHalfmoveClock(150);

        assertOutcome(at149, List.of(), GameStatus.ACTIVE, null, null);
        assertOutcome(
                at150,
                List.of(),
                GameStatus.FINISHED,
                GameResult.DRAW,
                GameOutcomeCause.SEVENTY_FIVE_MOVE_RULE);
    }

    @Test
    void pawnMoveAndCaptureResetTheHalfmoveClock() {
        var position = BoardPosition.restore(
                Map.of(
                        square("a1"), new Piece(PieceColor.WHITE, PieceType.KING),
                        square("h8"), new Piece(PieceColor.BLACK, PieceType.KING),
                        square("a2"), new Piece(PieceColor.WHITE, PieceType.PAWN),
                        square("b3"), new Piece(PieceColor.BLACK, PieceType.ROOK)),
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                null,
                149);

        var pawnMove = new ChessRules().evaluateMove(position, move("a2", "a3"));
        var capturePosition = positionWithHalfmoveClock(149);
        var captureSetup = capturePosition.pieceAt(square("h8")).orElseThrow();
        var captureBoard = BoardPosition.restore(
                Map.of(
                        square("a1"), new Piece(PieceColor.WHITE, PieceType.KING),
                        square("h8"), captureSetup,
                        square("a2"), new Piece(PieceColor.WHITE, PieceType.ROOK),
                        square("a7"), new Piece(PieceColor.BLACK, PieceType.KNIGHT)),
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                null,
                149);
        var capture = new ChessRules().evaluateMove(captureBoard, move("a2", "a7"));

        assertEquals(0, assertInstanceOf(LegalMove.class, pawnMove).position().halfmoveClock());
        assertEquals(0, assertInstanceOf(LegalMove.class, capture).position().halfmoveClock());
    }

    @Test
    void enPassantCaptureResetsTheHalfmoveClock() {
        var position = BoardPosition.restore(
                Map.of(
                        square("a1"), new Piece(PieceColor.WHITE, PieceType.KING),
                        square("h8"), new Piece(PieceColor.BLACK, PieceType.KING),
                        square("e5"), new Piece(PieceColor.WHITE, PieceType.PAWN),
                        square("d5"), new Piece(PieceColor.BLACK, PieceType.PAWN)),
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                square("d6"),
                149);
        var result = chessRules.evaluateMove(position, move("e5", "d6"));

        assertEquals(0, assertInstanceOf(LegalMove.class, result).position().halfmoveClock());
    }

    @Test
    void quietMovesIncrementTheHalfmoveClock() {
        var position = positionWithHalfmoveClock(20);
        var result = chessRules.evaluateMove(position, move("a2", "b2"));

        assertEquals(21, assertInstanceOf(LegalMove.class, result).position().halfmoveClock());
    }

    @Test
    void checkmateTakesPrecedenceOverTheSeventyFiveMoveRule() {
        var checkmateAtLimit = BoardPosition.restore(
                Map.of(
                        square("a8"), new Piece(PieceColor.BLACK, PieceType.KING),
                        square("c6"), new Piece(PieceColor.WHITE, PieceType.KING),
                        square("b7"), new Piece(PieceColor.WHITE, PieceType.QUEEN)),
                PieceColor.BLACK,
                EnumSet.noneOf(CastlingRight.class),
                null,
                150);

        assertOutcome(
                checkmateAtLimit,
                List.of(),
                GameStatus.FINISHED,
                GameResult.WHITE_WINS,
                GameOutcomeCause.CHECKMATE);
    }

    @Test
    void rejectsHistoryWithMissingPlyNumbers() {
        var position = BoardPosition.initial();
        var invalidHistory = List.of(new MoveRecord(2, move("g1", "f3"), position));

        assertThrows(
                IllegalArgumentException.class,
                () -> chessRules.evaluateOutcome(position, invalidHistory));
    }

    @Test
    void noAutomaticOutcomeLeavesTheGameActive() {
        assertOutcome(
                BoardPosition.initial(),
                List.of(),
                GameStatus.ACTIVE,
                null,
                null);
    }

    private List<MoveRecord> repeatedKnightCycle(int plies) {
        var moves = new Move[] {
                move("g1", "f3"),
                move("g8", "f6"),
                move("f3", "g1"),
                move("f6", "g8")
        };
        var history = new ArrayList<MoveRecord>();
        var currentPosition = BoardPosition.initial();
        for (int ply = 1; ply <= plies; ply++) {
            var result = chessRules.evaluateMove(currentPosition, moves[(ply - 1) % moves.length]);
            currentPosition = ((LegalMove) result).position();
            history.add(new MoveRecord(ply, moves[(ply - 1) % moves.length], currentPosition));
        }
        return List.copyOf(history);
    }

    private List<MoveRecord> repeatedSnapshotRecords(BoardPosition snapshot, int plies) {
        var records = new ArrayList<MoveRecord>();
        var move = move("a1", "a2");
        for (int ply = 1; ply <= plies; ply++) {
            records.add(new MoveRecord(ply, move, snapshot));
        }
        return List.copyOf(records);
    }

    private BoardPosition positionWithHalfmoveClock(int halfmoveClock) {
        return BoardPosition.restore(
                Map.of(
                        square("a1"), new Piece(PieceColor.WHITE, PieceType.KING),
                        square("h8"), new Piece(PieceColor.BLACK, PieceType.KING),
                        square("a2"), new Piece(PieceColor.WHITE, PieceType.ROOK)),
                PieceColor.WHITE,
                EnumSet.noneOf(CastlingRight.class),
                null,
                halfmoveClock);
    }

    private BoardPosition position(PieceColor sideToMove, PieceAt... pieces) {
        var board = new HashMap<Square, Piece>();
        for (var entry : pieces) {
            board.put(square(entry.square()), entry.piece());
        }
        return BoardPosition.restore(
                board,
                sideToMove,
                EnumSet.noneOf(CastlingRight.class),
                null,
                0);
    }

    private PieceAt piece(String square, PieceColor color, PieceType type) {
        return new PieceAt(square, new Piece(color, type));
    }

    private void assertOutcome(
            BoardPosition position,
            List<MoveRecord> history,
            GameStatus expectedStatus,
            GameResult expectedResult,
            GameOutcomeCause expectedCause) {
        var outcome = chessRules.evaluateOutcome(position, history);

        assertEquals(expectedStatus, outcome.status());
        assertEquals(expectedResult, outcome.result().orElse(null));
        assertEquals(expectedCause, outcome.cause().orElse(null));
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }

    private record PieceAt(String square, Piece piece) {
    }
}
