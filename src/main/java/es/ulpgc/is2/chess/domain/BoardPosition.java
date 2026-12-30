package es.ulpgc.is2.chess.domain;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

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
    private final Set<CastlingRight> castlingRights;
    private final Square enPassantTarget;
    private final int halfmoveClock;

    private BoardPosition(
            Map<Square, Piece> pieces,
            PieceColor sideToMove,
            Set<CastlingRight> castlingRights,
            Square enPassantTarget,
            int halfmoveClock) {
        this.pieces = Map.copyOf(Objects.requireNonNull(pieces, "pieces"));
        this.sideToMove = Objects.requireNonNull(sideToMove, "sideToMove");
        this.castlingRights = Set.copyOf(Objects.requireNonNull(castlingRights, "castlingRights"));
        this.enPassantTarget = enPassantTarget;
        if (halfmoveClock < 0) {
            throw new IllegalArgumentException("Halfmove clock cannot be negative");
        }
        this.halfmoveClock = halfmoveClock;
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

        return new BoardPosition(
                pieces,
                PieceColor.WHITE,
                EnumSet.allOf(CastlingRight.class),
                null,
                0);
    }

    static BoardPosition restore(
            Map<Square, Piece> pieces,
            PieceColor sideToMove,
            Set<CastlingRight> castlingRights,
            Square enPassantTarget,
            int halfmoveClock) {
        return new BoardPosition(pieces, sideToMove, castlingRights, enPassantTarget, halfmoveClock);
    }

    public static BoardPosition reconstruct(
            Map<Square, Piece> pieces,
            PieceColor sideToMove,
            Set<CastlingRight> castlingRights,
            Square enPassantTarget,
            int halfmoveClock) {
        return new BoardPosition(pieces, sideToMove, castlingRights, enPassantTarget, halfmoveClock);
    }

    public Optional<Piece> pieceAt(Square square) {
        return Optional.ofNullable(pieces.get(Objects.requireNonNull(square, "square")));
    }

    public PieceColor sideToMove() {
        return sideToMove;
    }

    public boolean canCastle(PieceColor color, CastleSide side) {
        Objects.requireNonNull(color, "color");
        Objects.requireNonNull(side, "side");
        return castlingRights.contains(CastlingRight.forColorAndSide(color, side));
    }

    public Optional<Square> enPassantTarget() {
        return Optional.ofNullable(enPassantTarget);
    }

    public int halfmoveClock() {
        return halfmoveClock;
    }

    Map<Square, Piece> pieces() {
        return pieces;
    }

    Set<CastlingRight> castlingRights() {
        return castlingRights;
    }

    boolean matchesRecordedState(BoardPosition other) {
        return pieces.equals(other.pieces)
                && sideToMove == other.sideToMove
                && castlingRights.equals(other.castlingRights)
                && Objects.equals(enPassantTarget, other.enPassantTarget);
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
        var nextEnPassantTarget = doublePawnAdvance(movingPiece, move)
                ? intermediateSquare(move)
                : null;
        return transitionedPosition(
                updatedPieces,
                movingPiece,
                move,
                pieces.get(move.to()),
                nextEnPassantTarget);
    }

    BoardPosition applyLegalMove(Move move) {
        Objects.requireNonNull(move, "move");
        var movingPiece = pieces.get(move.from());
        if (movingPiece == null) {
            throw new IllegalArgumentException("No piece at source square " + move.from());
        }

        var updatedPieces = new HashMap<>(pieces);
        updatedPieces.remove(move.from());
        var capturedPiece = pieces.get(move.to());

        if (isCastlingMove(movingPiece, move)) {
            var rookFrom = rookHomeSquare(movingPiece.color(), castlingSide(move));
            var rookTo = rookDestinationSquare(movingPiece.color(), castlingSide(move));
            var rook = updatedPieces.remove(rookFrom);
            updatedPieces.put(rookTo, rook);
        } else if (isEnPassantCapture(movingPiece, move)) {
            var capturedPawnSquare = new Square(move.to().file(), move.from().rank());
            capturedPiece = updatedPieces.remove(capturedPawnSquare);
        }

        var placedPiece = move.promotion()
                .map(promotionType -> new Piece(movingPiece.color(), promotionType))
                .orElse(movingPiece);
        updatedPieces.put(move.to(), placedPiece);

        var nextEnPassantTarget = doublePawnAdvance(movingPiece, move)
                ? intermediateSquare(move)
                : null;
        return transitionedPosition(updatedPieces, movingPiece, move, capturedPiece, nextEnPassantTarget);
    }

    private BoardPosition transitionedPosition(
            Map<Square, Piece> updatedPieces,
            Piece movingPiece,
            Move move,
            Piece capturedPiece,
            Square nextEnPassantTarget) {
        var updatedRights = EnumSet.noneOf(CastlingRight.class);
        updatedRights.addAll(castlingRights);
        if (movingPiece.type() == PieceType.KING) {
            clearCastlingRights(updatedRights, movingPiece.color());
        }
        if (movingPiece.type() == PieceType.ROOK) {
            clearRookRight(updatedRights, movingPiece.color(), move.from());
        }
        if (capturedPiece != null && capturedPiece.type() == PieceType.ROOK) {
            clearRookRight(updatedRights, capturedPiece.color(), move.to());
        }
        return new BoardPosition(
                updatedPieces,
                sideToMove.opposite(),
                updatedRights,
                nextEnPassantTarget,
                movingPiece.type() == PieceType.PAWN || capturedPiece != null
                        ? 0
                        : halfmoveClock + 1);
    }

    private boolean isEnPassantCapture(Piece piece, Move move) {
        return piece.type() == PieceType.PAWN
                && move.from().file() != move.to().file()
                && pieces.get(move.to()) == null
                && enPassantTarget != null
                && enPassantTarget.equals(move.to());
    }

    private static boolean isCastlingMove(Piece piece, Move move) {
        return piece.type() == PieceType.KING
                && move.from().rank() == move.to().rank()
                && Math.abs(move.from().file() - move.to().file()) == 2;
    }

    private static CastleSide castlingSide(Move move) {
        return move.to().file() > move.from().file()
                ? CastleSide.KING_SIDE
                : CastleSide.QUEEN_SIDE;
    }

    private static boolean doublePawnAdvance(Piece piece, Move move) {
        return piece.type() == PieceType.PAWN
                && move.from().file() == move.to().file()
                && Math.abs(move.from().rank() - move.to().rank()) == 2;
    }

    private static Square intermediateSquare(Move move) {
        return new Square(
                move.from().file(),
                (move.from().rank() + move.to().rank()) / 2);
    }

    private static void clearCastlingRights(Set<CastlingRight> rights, PieceColor color) {
        rights.remove(CastlingRight.forColorAndSide(color, CastleSide.KING_SIDE));
        rights.remove(CastlingRight.forColorAndSide(color, CastleSide.QUEEN_SIDE));
    }

    private static void clearRookRight(
            Set<CastlingRight> rights,
            PieceColor color,
            Square rookSquare) {
        if (rookSquare.equals(rookHomeSquare(color, CastleSide.KING_SIDE))) {
            rights.remove(CastlingRight.forColorAndSide(color, CastleSide.KING_SIDE));
        } else if (rookSquare.equals(rookHomeSquare(color, CastleSide.QUEEN_SIDE))) {
            rights.remove(CastlingRight.forColorAndSide(color, CastleSide.QUEEN_SIDE));
        }
    }

    private static Square rookHomeSquare(PieceColor color, CastleSide side) {
        var rank = color == PieceColor.WHITE ? 1 : 8;
        var file = side == CastleSide.KING_SIDE ? 'h' : 'a';
        return new Square(file, rank);
    }

    private static Square rookDestinationSquare(PieceColor color, CastleSide side) {
        var rank = color == PieceColor.WHITE ? 1 : 8;
        var file = side == CastleSide.KING_SIDE ? 'f' : 'd';
        return new Square(file, rank);
    }
}
