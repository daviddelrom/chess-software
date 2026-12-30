package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.BoardPosition;
import es.ulpgc.is2.chess.domain.GameOutcome;
import es.ulpgc.is2.chess.domain.MoveRecord;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RoomState(
        String roomCode,
        String gameId,
        RoomStatus status,
        BoardPosition position,
        PieceColor sideToMove,
        List<MoveRecord> moveHistory,
        GameOutcome outcome,
        Optional<PieceColor> pendingDrawOfferFrom,
        Optional<PlayerPresence> opponentPresence) implements RoomOperationResult {
    public RoomState {
        Objects.requireNonNull(roomCode, "roomCode");
        Objects.requireNonNull(gameId, "gameId");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(sideToMove, "sideToMove");
        moveHistory = List.copyOf(Objects.requireNonNull(moveHistory, "moveHistory"));
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(pendingDrawOfferFrom, "pendingDrawOfferFrom");
        Objects.requireNonNull(opponentPresence, "opponentPresence");
    }

    static RoomState from(Room room, String playerSessionId, Instant now) {
        var opponent = room.players().stream()
                .filter(player -> !player.playerSessionId().equals(playerSessionId))
                .findFirst();
        return new RoomState(
                room.roomCode(),
                room.gameId(),
                room.status(),
                room.position(),
                room.position().sideToMove(),
                room.moveHistory(),
                room.outcome(),
                room.pendingDrawOfferFrom(),
                opponent.map(player -> presenceAt(player, now)));
    }

    static PlayerPresence presenceAt(RoomPlayer player, Instant now) {
        var secondsSinceHeartbeat = Duration.between(player.lastHeartbeatAt(), now).getSeconds();
        return secondsSinceHeartbeat < 10
                ? PlayerPresence.ONLINE
                : PlayerPresence.DISCONNECTED;
    }
}
