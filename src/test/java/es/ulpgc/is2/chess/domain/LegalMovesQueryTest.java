package es.ulpgc.is2.chess.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LegalMovesQueryTest {
    private final ChessRules rules = new ChessRules();

    @Test
    void listsOnlyMovesThatResolveCheck() {
        var position = position(Map.of(
                square("e1"), piece(PieceColor.WHITE, PieceType.KING),
                square("a1"), piece(PieceColor.WHITE, PieceType.ROOK),
                square("e8"), piece(PieceColor.BLACK, PieceType.ROOK),
                square("a8"), piece(PieceColor.BLACK, PieceType.KING)), Set.of(), null);

        assertTrue(rules.isInCheck(position, PieceColor.WHITE));
        assertTrue(rules.legalMovesFrom(position, square("a1")).isEmpty());
        assertFalse(rules.legalMovesFrom(position, square("e1")).contains(
                new Move(square("e1"), square("e2"))));
        assertFalse(rules.legalMovesFrom(position, square("e1")).isEmpty());
    }

    @Test
    void enumeratesPromotionChoicesIncludingCaptures() {
        var position = position(Map.of(
                square("e1"), piece(PieceColor.WHITE, PieceType.KING),
                square("a7"), piece(PieceColor.WHITE, PieceType.PAWN),
                square("h8"), piece(PieceColor.BLACK, PieceType.KING),
                square("b8"), piece(PieceColor.BLACK, PieceType.ROOK)), Set.of(), null);
        var moves = rules.legalMovesFrom(position, square("a7"));
        assertEquals(8, moves.size());
        for (var destination : Set.of(square("a8"), square("b8"))) {
            for (var type : Set.of(PieceType.QUEEN, PieceType.ROOK, PieceType.BISHOP, PieceType.KNIGHT)) {
                assertTrue(moves.contains(new Move(square("a7"), destination, type)));
            }
        }
        assertEquals(piece(PieceColor.WHITE, PieceType.PAWN), position.pieceAt(square("a7")).orElseThrow());
    }

    @Test
    void includesCastlingAndEnPassantButExcludesKingExposure() {
        var castle = position(Map.of(
                square("e1"), piece(PieceColor.WHITE, PieceType.KING),
                square("h1"), piece(PieceColor.WHITE, PieceType.ROOK),
                square("e8"), piece(PieceColor.BLACK, PieceType.KING)),
                Set.of(CastlingRight.WHITE_KING_SIDE), null);
        assertTrue(rules.legalMovesFrom(castle, square("e1")).contains(
                new Move(square("e1"), square("g1"))));
        var enPassant = position(Map.of(
                square("e1"), piece(PieceColor.WHITE, PieceType.KING),
                square("h8"), piece(PieceColor.BLACK, PieceType.KING),
                square("e5"), piece(PieceColor.WHITE, PieceType.PAWN),
                square("d5"), piece(PieceColor.BLACK, PieceType.PAWN)), Set.of(), square("d6"));
        assertTrue(rules.legalMovesFrom(enPassant, square("e5")).contains(
                new Move(square("e5"), square("d6"))));
        var pinned = position(Map.of(
                square("e1"), piece(PieceColor.WHITE, PieceType.KING),
                square("h8"), piece(PieceColor.BLACK, PieceType.KING),
                square("e8"), piece(PieceColor.BLACK, PieceType.ROOK),
                square("e5"), piece(PieceColor.WHITE, PieceType.PAWN),
                square("d5"), piece(PieceColor.BLACK, PieceType.PAWN)), Set.of(), square("d6"));
        assertFalse(rules.legalMovesFrom(pinned, square("e5")).contains(
                new Move(square("e5"), square("d6"))));
        assertTrue(rules.legalMovesFrom(pinned, square("d5")).isEmpty());
        assertTrue(rules.legalMovesFrom(pinned, square("a3")).isEmpty());
    }

    private BoardPosition position(Map<Square, Piece> pieces, Set<CastlingRight> rights, Square enPassant) {
        return BoardPosition.reconstruct(pieces, PieceColor.WHITE, rights, enPassant, 0);
    }

    private Square square(String coordinate) {
        return new Square(coordinate.charAt(0), coordinate.charAt(1) - '0');
    }

    private Piece piece(PieceColor color, PieceType type) {
        return new Piece(color, type);
    }
}
