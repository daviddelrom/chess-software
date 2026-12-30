package es.ulpgc.is2.chess.domain;

import java.util.Objects;

public record RoomPlayer(String alias, String playerSessionId, PieceColor side) {
    public RoomPlayer {
        Objects.requireNonNull(alias, "alias");
        Objects.requireNonNull(playerSessionId, "playerSessionId");
        Objects.requireNonNull(side, "side");
        if (alias.isBlank()) {
            throw new IllegalArgumentException("Alias cannot be blank");
        }
        if (playerSessionId.isBlank()) {
            throw new IllegalArgumentException("Player session ID cannot be blank");
        }
    }
}
