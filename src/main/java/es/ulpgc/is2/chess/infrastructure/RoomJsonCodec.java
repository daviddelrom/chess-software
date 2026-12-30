package es.ulpgc.is2.chess.infrastructure;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.CastleSide;
import es.ulpgc.is2.chess.domain.CastlingRight;
import es.ulpgc.is2.chess.domain.GameOutcome;
import es.ulpgc.is2.chess.domain.GameOutcomeCause;
import es.ulpgc.is2.chess.domain.GameResult;
import es.ulpgc.is2.chess.domain.GameStatus;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.Piece;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.PieceType;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import es.ulpgc.is2.chess.domain.Square;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class RoomJsonCodec {
    private final Gson gson = new Gson();

    String encode(Room room) {
        var players = room.players().stream()
                .map(player -> new PlayerData(
                        player.alias(),
                        player.playerSessionId(),
                        player.side().name(),
                        player.lastHeartbeatAt().toString()))
                .toList();
        var moveHistory = room.moveHistory().stream()
                .map(this::encodeMoveRecord)
                .toList();
        var data = new RoomData(
                room.roomCode(),
                room.gameId(),
                room.status().name(),
                players,
                encodePosition(room.position()),
                moveHistory,
                room.outcome().status().name(),
                room.outcome().result().map(Enum::name).orElse(null),
                room.outcome().cause().map(Enum::name).orElse(null),
                room.pendingDrawOfferFrom().map(Enum::name).orElse(null),
                room.createdAt().map(Instant::toString).orElse(null),
                room.finishedAt().map(Instant::toString).orElse(null));
        return gson.toJson(data);
    }

    Room decode(String json) {
        try {
            var data = gson.fromJson(json, RoomData.class);
            if (data == null) {
                throw new IllegalArgumentException("Stored room data is empty");
            }
            var players = data.players().stream()
                    .map(player -> new RoomPlayer(
                            player.alias(),
                            player.playerSessionId(),
                            PieceColor.valueOf(player.side()),
                            Instant.parse(player.lastHeartbeatAt())))
                    .toList();
            var history = data.moveHistory().stream()
                    .map(this::decodeMoveRecord)
                    .toList();
            var outcome = decodeOutcome(data);
            return new Room(
                    data.roomCode(),
                    data.gameId(),
                    RoomStatus.valueOf(data.status()),
                    players,
                    decodePosition(data.position()),
                    history,
                    outcome,
                    Optional.ofNullable(data.pendingDrawOfferFrom())
                            .map(PieceColor::valueOf),
                    Optional.ofNullable(data.createdAt()).map(Instant::parse),
                    Optional.ofNullable(data.finishedAt()).map(Instant::parse));
        } catch (JsonParseException | IllegalArgumentException | NullPointerException exception) {
            throw new IllegalArgumentException("Stored room data is invalid", exception);
        }
    }

    private MoveRecordData encodeMoveRecord(MoveRecord moveRecord) {
        return new MoveRecordData(
                moveRecord.ply(),
                encodeMove(moveRecord.move()),
                encodePosition(moveRecord.positionAfterMove()));
    }

    private MoveRecord decodeMoveRecord(MoveRecordData data) {
        return new MoveRecord(
                data.ply(),
                decodeMove(data.move()),
                decodePosition(data.positionAfterMove()));
    }

    private MoveData encodeMove(Move move) {
        return new MoveData(
                coordinate(move.from()),
                coordinate(move.to()),
                move.promotion().map(Enum::name).orElse(null));
    }

    private Move decodeMove(MoveData data) {
        return new Move(
                parseSquare(data.from()),
                parseSquare(data.to()),
                Optional.ofNullable(data.promotion()).map(PieceType::valueOf));
    }

    private PositionData encodePosition(BoardPosition position) {
        var pieces = new ArrayList<PieceData>();
        for (char file = 'a'; file <= 'h'; file++) {
            for (int rank = 1; rank <= 8; rank++) {
                var square = new Square(file, rank);
                position.pieceAt(square).ifPresent(piece -> pieces.add(
                        new PieceData(coordinate(square), piece.color().name(), piece.type().name())));
            }
        }
        var castlingRights = new ArrayList<String>();
        for (var color : PieceColor.values()) {
            for (var side : CastleSide.values()) {
                var right = CastlingRight.forColorAndSide(color, side);
                if (position.canCastle(color, side)) {
                    castlingRights.add(right.name());
                }
            }
        }
        return new PositionData(
                pieces,
                position.sideToMove().name(),
                castlingRights,
                position.enPassantTarget().map(RoomJsonCodec::coordinate).orElse(null),
                position.halfmoveClock());
    }

    private BoardPosition decodePosition(PositionData data) {
        var pieces = new HashMap<Square, Piece>();
        data.pieces().forEach(piece -> pieces.put(
                parseSquare(piece.square()),
                new Piece(PieceColor.valueOf(piece.color()), PieceType.valueOf(piece.type()))));
        var castlingRights = EnumSet.noneOf(CastlingRight.class);
        data.castlingRights().stream()
                .map(CastlingRight::valueOf)
                .forEach(castlingRights::add);
        return BoardPosition.reconstruct(
                pieces,
                PieceColor.valueOf(data.sideToMove()),
                castlingRights,
                Optional.ofNullable(data.enPassantTarget()).map(this::parseSquare).orElse(null),
                data.halfmoveClock());
    }

    private GameOutcome decodeOutcome(RoomData data) {
        var status = GameStatus.valueOf(data.outcomeStatus());
        if (status == GameStatus.ACTIVE) {
            return GameOutcome.active();
        }
        return GameOutcome.finished(
                GameResult.valueOf(data.result()),
                GameOutcomeCause.valueOf(data.resultCause()));
    }

    private Square parseSquare(String coordinate) {
        if (coordinate == null || coordinate.length() != 2) {
            throw new IllegalArgumentException("Stored square coordinate is invalid");
        }
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }

    private static String coordinate(Square square) {
        return new String(new char[] {square.file(), (char) ('0' + square.rank())});
    }

    private record RoomData(
            String roomCode,
            String gameId,
            String status,
            List<PlayerData> players,
            PositionData position,
            List<MoveRecordData> moveHistory,
            String outcomeStatus,
            String result,
            String resultCause,
            String pendingDrawOfferFrom,
            String createdAt,
            String finishedAt) {
    }

    private record PlayerData(
            String alias,
            String playerSessionId,
            String side,
            String lastHeartbeatAt) {
    }

    private record PieceData(String square, String color, String type) {
    }

    private record PositionData(
            List<PieceData> pieces,
            String sideToMove,
            List<String> castlingRights,
            String enPassantTarget,
            int halfmoveClock) {
    }

    private record MoveData(String from, String to, String promotion) {
    }

    private record MoveRecordData(int ply, MoveData move, PositionData positionAfterMove) {
    }
}
