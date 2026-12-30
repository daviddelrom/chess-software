package es.ulpgc.is2.chess.domain;

import java.time.Instant;
import java.util.Objects;

public record RoomPlayer(String alias, String playerSessionId, PieceColor side, Instant lastHeartbeatAt) {
    public RoomPlayer {
        Objects.requireNonNull(alias, "alias");
        Objects.requireNonNull(playerSessionId, "playerSessionId");
        Objects.requireNonNull(side, "side");
        Objects.requireNonNull(lastHeartbeatAt, "lastHeartbeatAt");
        if (alias.isBlank()) {
            throw new IllegalArgumentException("Alias cannot be blank");
        }
        if (playerSessionId.isBlank()) {
            throw new IllegalArgumentException("Player session ID cannot be blank");
        }
    }

    public RoomPlayer(String alias, String playerSessionId, PieceColor side) {
        this(alias, playerSessionId, side, Instant.EPOCH);
    }

    public RoomPlayer recordHeartbeat(Instant heartbeatAt) {
        Objects.requireNonNull(heartbeatAt, "heartbeatAt");
        return new RoomPlayer(alias, playerSessionId, side, heartbeatAt);
    }
}
