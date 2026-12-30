package es.ulpgc.is2.chess.domain;

enum CastlingRight {
    WHITE_KING_SIDE,
    WHITE_QUEEN_SIDE,
    BLACK_KING_SIDE,
    BLACK_QUEEN_SIDE;

    static CastlingRight forColorAndSide(PieceColor color, CastleSide side) {
        return switch (color) {
            case WHITE -> side == CastleSide.KING_SIDE ? WHITE_KING_SIDE : WHITE_QUEEN_SIDE;
            case BLACK -> side == CastleSide.KING_SIDE ? BLACK_KING_SIDE : BLACK_QUEEN_SIDE;
        };
    }
}
