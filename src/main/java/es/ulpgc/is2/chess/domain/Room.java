package es.ulpgc.is2.chess.domain;

import java.util.List;
import java.util.Objects;

public record Room(
        String roomCode,
        String gameId,
        RoomStatus status,
        List<RoomPlayer> players) {
    public Room {
        requireText(roomCode, "roomCode");
        requireText(gameId, "gameId");
        Objects.requireNonNull(status, "status");
        players = List.copyOf(Objects.requireNonNull(players, "players"));
        if (players.size() < 1 || players.size() > 2) {
            throw new IllegalArgumentException("A room must contain one or two players");
        }
        if (players.getFirst().side() != PieceColor.WHITE) {
            throw new IllegalArgumentException("The room host must play white");
        }
        if (players.size() == 1 && status != RoomStatus.WAITING) {
            throw new IllegalArgumentException("A room with one player must be waiting");
        }
        if (players.size() == 2
                && (status != RoomStatus.PLAYING
                        || players.get(1).side() != PieceColor.BLACK)) {
            throw new IllegalArgumentException("A room with two players must be playing");
        }
        if (players.stream().map(RoomPlayer::playerSessionId).distinct().count() != players.size()) {
            throw new IllegalArgumentException("Room player sessions must be unique");
        }
    }

    public static Room waiting(String roomCode, String gameId, RoomPlayer host) {
        Objects.requireNonNull(host, "host");
        if (host.side() != PieceColor.WHITE) {
            throw new IllegalArgumentException("The room host must play white");
        }
        return new Room(roomCode, gameId, RoomStatus.WAITING, List.of(host));
    }

    public Room join(RoomPlayer guest) {
        Objects.requireNonNull(guest, "guest");
        if (status != RoomStatus.WAITING) {
            throw new IllegalStateException("Only a waiting room can be joined");
        }
        if (guest.side() != PieceColor.BLACK) {
            throw new IllegalArgumentException("The guest must play black");
        }
        return new Room(roomCode, gameId, RoomStatus.PLAYING, List.of(players.getFirst(), guest));
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
    }
}
