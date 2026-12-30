package es.ulpgc.is2.chess.domain;

import java.util.Map;
import java.util.Set;

record PositionKey(
        Map<Square, Piece> pieces,
        PieceColor sideToMove,
        Set<CastlingRight> castlingRights,
        Square enPassantTarget) {
    PositionKey {
        pieces = Map.copyOf(pieces);
        castlingRights = Set.copyOf(castlingRights);
    }
}
