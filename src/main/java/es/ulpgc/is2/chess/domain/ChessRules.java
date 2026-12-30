package es.ulpgc.is2.chess.domain;

import java.util.Objects;
import java.util.Optional;

public final class ChessRules {
    public MoveValidation evaluateMove(BoardPosition position, Move move) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(move, "move");

        var movingPiece = position.pieceAt(move.from());
        if (movingPiece.isEmpty()) {
            return new IllegalMove(IllegalMoveReason.NO_PIECE_AT_SOURCE);
        }

        var piece = movingPiece.orElseThrow();
        if (piece.color() != position.sideToMove()) {
            return new IllegalMove(IllegalMoveReason.WRONG_SIDE_TO_MOVE);
        }
        if (piece.type() != PieceType.PAWN && move.promotion().isPresent()) {
            return new IllegalMove(IllegalMoveReason.PROMOTION_NOT_ALLOWED);
        }
        if (move.from().equals(move.to())) {
            return new IllegalMove(IllegalMoveReason.ILLEGAL_MOVEMENT);
        }

        var destinationPiece = position.pieceAt(move.to());
        if (destinationPiece.isPresent() && destinationPiece.orElseThrow().color() == piece.color()) {
            return new IllegalMove(IllegalMoveReason.DESTINATION_OCCUPIED_BY_OWN_PIECE);
        }
        if (destinationPiece.isPresent() && destinationPiece.orElseThrow().type() == PieceType.KING) {
            return new IllegalMove(IllegalMoveReason.KING_CAPTURE_NOT_ALLOWED);
        }

        var movementFailure = movementFailure(position, piece, move, destinationPiece);
        if (movementFailure.isPresent()) {
            return new IllegalMove(movementFailure.orElseThrow());
        }

        var resultingPosition = position.applyLegalMove(move);
        if (isInCheck(resultingPosition, piece.color())) {
            return new IllegalMove(IllegalMoveReason.MOVE_LEAVES_KING_IN_CHECK);
        }

        return new LegalMove(resultingPosition);
    }

    public boolean isInCheck(BoardPosition position, PieceColor kingColor) {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(kingColor, "kingColor");

        var kingSquare = findKing(position, kingColor);
        return isSquareAttacked(position, kingSquare, kingColor.opposite());
    }

    private Square findKing(BoardPosition position, PieceColor kingColor) {
        for (char file = 'a'; file <= 'h'; file++) {
            for (int rank = 1; rank <= 8; rank++) {
                var square = new Square(file, rank);
                var piece = position.pieceAt(square);
                if (piece.isPresent()
                        && piece.orElseThrow().color() == kingColor
                        && piece.orElseThrow().type() == PieceType.KING) {
                    return square;
                }
            }
        }
        throw new IllegalStateException("Position has no king for " + kingColor);
    }

    private boolean isSquareAttacked(
            BoardPosition position,
            Square target,
            PieceColor attackingColor) {
        for (char file = 'a'; file <= 'h'; file++) {
            for (int rank = 1; rank <= 8; rank++) {
                var source = new Square(file, rank);
                var piece = position.pieceAt(source);
                if (piece.isPresent()
                        && piece.orElseThrow().color() == attackingColor
                        && pieceAttacksSquare(position, piece.orElseThrow(), source, target)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean pieceAttacksSquare(
            BoardPosition position,
            Piece piece,
            Square source,
            Square target) {
        var fileChange = target.file() - source.file();
        var rankChange = target.rank() - source.rank();
        var fileDistance = Math.abs(fileChange);
        var rankDistance = Math.abs(rankChange);

        return switch (piece.type()) {
            case PAWN -> rankChange == (piece.color() == PieceColor.WHITE ? 1 : -1)
                    && fileDistance == 1;
            case KNIGHT -> isKnightMove(fileDistance, rankDistance);
            case KING -> isKingMove(fileDistance, rankDistance);
            case ROOK -> (fileChange == 0 || rankChange == 0)
                    && pathIsClear(position, new Move(source, target));
            case BISHOP -> fileDistance == rankDistance
                    && pathIsClear(position, new Move(source, target));
            case QUEEN -> (fileDistance == rankDistance || fileChange == 0 || rankChange == 0)
                    && pathIsClear(position, new Move(source, target));
        };
    }

    private Optional<IllegalMoveReason> movementFailure(
            BoardPosition position,
            Piece piece,
            Move move,
            Optional<Piece> destinationPiece) {
        var fileDistance = Math.abs(move.to().file() - move.from().file());
        var rankDistance = Math.abs(move.to().rank() - move.from().rank());

        return switch (piece.type()) {
            case PAWN -> pawnMovementFailure(
                    position, piece, move, destinationPiece, fileDistance);
            case KNIGHT -> isKnightMove(fileDistance, rankDistance)
                    ? Optional.empty()
                    : Optional.of(IllegalMoveReason.ILLEGAL_MOVEMENT);
            case KING -> fileDistance == 2 && rankDistance == 0
                    ? castlingFailure(position, piece, move)
                    : isKingMove(fileDistance, rankDistance)
                            ? Optional.empty()
                            : Optional.of(IllegalMoveReason.ILLEGAL_MOVEMENT);
            case ROOK -> slidingMovementFailure(
                    position,
                    move,
                    fileDistance == 0 || rankDistance == 0,
                    fileDistance,
                    rankDistance);
            case BISHOP -> slidingMovementFailure(
                    position,
                    move,
                    fileDistance == rankDistance,
                    fileDistance,
                    rankDistance);
            case QUEEN -> slidingMovementFailure(
                    position,
                    move,
                    fileDistance == rankDistance || fileDistance == 0 || rankDistance == 0,
                    fileDistance,
                    rankDistance);
        };
    }

    private Optional<IllegalMoveReason> pawnMovementFailure(
            BoardPosition position,
            Piece piece,
            Move move,
            Optional<Piece> destinationPiece,
            int fileDistance) {
        var direction = piece.color() == PieceColor.WHITE ? 1 : -1;
        var rankChange = move.to().rank() - move.from().rank();
        var movingForward = rankChange == direction;
        var movingTwoSquares = rankChange == 2 * direction;
        var destinationIsEmpty = destinationPiece.isEmpty();

        if (fileDistance == 0 && movingForward && destinationIsEmpty) {
            return promotionFailure(piece, move);
        }

        if (fileDistance == 0
                && movingTwoSquares
                && move.from().rank() == startingRank(piece.color())
                && destinationIsEmpty) {
            if (!pathIsClear(position, move)) {
                return Optional.of(IllegalMoveReason.PATH_BLOCKED);
            }
            return promotionFailure(piece, move);
        }

        if (fileDistance == 1
                && movingForward
                && (destinationPiece.isPresent() || isAvailableEnPassant(position, piece, move))) {
            return promotionFailure(piece, move);
        }

        if (move.promotion().isPresent()) {
            return Optional.of(IllegalMoveReason.PROMOTION_NOT_ALLOWED);
        }
        return Optional.of(IllegalMoveReason.ILLEGAL_MOVEMENT);
    }

    private Optional<IllegalMoveReason> promotionFailure(Piece piece, Move move) {
        var promotionRank = piece.color() == PieceColor.WHITE ? 8 : 1;
        if (move.to().rank() == promotionRank) {
            if (move.promotion().isEmpty()) {
                return Optional.of(IllegalMoveReason.SPECIAL_MOVE_REQUIRED);
            }
            var promotionType = move.promotion().orElseThrow();
            if (promotionType == PieceType.KING || promotionType == PieceType.PAWN) {
                return Optional.of(IllegalMoveReason.INVALID_PROMOTION_PIECE);
            }
            return Optional.empty();
        }
        if (move.promotion().isPresent()) {
            return Optional.of(IllegalMoveReason.PROMOTION_NOT_ALLOWED);
        }
        return Optional.empty();
    }

    private boolean isAvailableEnPassant(BoardPosition position, Piece piece, Move move) {
        if (position.enPassantTarget().filter(move.to()::equals).isEmpty()) {
            return false;
        }
        var capturedPawnSquare = new Square(move.to().file(), move.from().rank());
        var capturedPawn = position.pieceAt(capturedPawnSquare);
        return capturedPawn.isPresent()
                && capturedPawn.orElseThrow().type() == PieceType.PAWN
                && capturedPawn.orElseThrow().color() != piece.color();
    }

    private Optional<IllegalMoveReason> castlingFailure(
            BoardPosition position,
            Piece king,
            Move move) {
        var castleSide = move.to().file() > move.from().file()
                ? CastleSide.KING_SIDE
                : CastleSide.QUEEN_SIDE;
        var homeRank = king.color() == PieceColor.WHITE ? 1 : 8;
        var expectedFrom = new Square('e', homeRank);
        var expectedTo = new Square(
                castleSide == CastleSide.KING_SIDE ? 'g' : 'c',
                homeRank);
        if (!move.from().equals(expectedFrom)
                || !move.to().equals(expectedTo)
                || !position.canCastle(king.color(), castleSide)) {
            return Optional.of(IllegalMoveReason.CASTLING_NOT_ALLOWED);
        }

        var rookSquare = new Square(
                castleSide == CastleSide.KING_SIDE ? 'h' : 'a',
                homeRank);
        var rook = position.pieceAt(rookSquare);
        if (rook.isEmpty()
                || rook.orElseThrow().color() != king.color()
                || rook.orElseThrow().type() != PieceType.ROOK) {
            return Optional.of(IllegalMoveReason.CASTLING_NOT_ALLOWED);
        }

        var requiredEmptyFiles = castleSide == CastleSide.KING_SIDE
                ? new char[] {'f', 'g'}
                : new char[] {'b', 'c', 'd'};
        for (var file : requiredEmptyFiles) {
            if (position.pieceAt(new Square(file, homeRank)).isPresent()) {
                return Optional.of(IllegalMoveReason.CASTLING_NOT_ALLOWED);
            }
        }

        var transitSquare = new Square(
                castleSide == CastleSide.KING_SIDE ? 'f' : 'd',
                homeRank);
        var opponentColor = king.color().opposite();
        if (isInCheck(position, king.color())
                || isSquareAttacked(position, transitSquare, opponentColor)) {
            return Optional.of(IllegalMoveReason.CASTLING_NOT_ALLOWED);
        }
        return Optional.empty();
    }

    private static int startingRank(PieceColor color) {
        return color == PieceColor.WHITE ? 2 : 7;
    }

    private Optional<IllegalMoveReason> slidingMovementFailure(
            BoardPosition position,
            Move move,
            boolean followsSlidingLine,
            int fileDistance,
            int rankDistance) {
        if (!followsSlidingLine || (fileDistance == 0 && rankDistance == 0)) {
            return Optional.of(IllegalMoveReason.ILLEGAL_MOVEMENT);
        }
        if (!pathIsClear(position, move)) {
            return Optional.of(IllegalMoveReason.PATH_BLOCKED);
        }
        return Optional.empty();
    }

    private boolean pathIsClear(BoardPosition position, Move move) {
        var fileStep = Integer.signum(move.to().file() - move.from().file());
        var rankStep = Integer.signum(move.to().rank() - move.from().rank());
        var file = move.from().file() + fileStep;
        var rank = move.from().rank() + rankStep;

        while (file != move.to().file() || rank != move.to().rank()) {
            if (position.pieceAt(new Square((char) file, rank)).isPresent()) {
                return false;
            }
            file += fileStep;
            rank += rankStep;
        }
        return true;
    }

    private boolean isKnightMove(int fileDistance, int rankDistance) {
        return (fileDistance == 1 && rankDistance == 2)
                || (fileDistance == 2 && rankDistance == 1);
    }

    private boolean isKingMove(int fileDistance, int rankDistance) {
        return Math.max(fileDistance, rankDistance) == 1;
    }
}
