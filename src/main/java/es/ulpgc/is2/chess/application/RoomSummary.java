package es.ulpgc.is2.chess.application;

import java.util.Objects;

public record RoomSummary(String roomCode, String hostAlias, int openSeats) {
    public RoomSummary {
        Objects.requireNonNull(roomCode, "roomCode");
        Objects.requireNonNull(hostAlias, "hostAlias");
        if (openSeats != 1) {
            throw new IllegalArgumentException("An open room must have exactly one open seat");
        }
    }
}
