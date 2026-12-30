package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.GameOutcomeCause;
import es.ulpgc.is2.chess.domain.GameResult;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.RoomStatus;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record GameHistory(
        String gameId,
        List<Player> players,
        List<Move> orderedMoves,
        RoomStatus status,
        Optional<GameResult> result,
        Optional<GameOutcomeCause> resultCause,
        Timestamps timestamps) implements RoomOperationResult {
    public GameHistory {
        Objects.requireNonNull(gameId, "gameId");
        players = List.copyOf(Objects.requireNonNull(players, "players"));
        orderedMoves = List.copyOf(Objects.requireNonNull(orderedMoves, "orderedMoves"));
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(resultCause, "resultCause");
        Objects.requireNonNull(timestamps, "timestamps");
    }

    public record Player(String alias, PieceColor side) {
    }

    public record Move(int ply, String from, String to, String promotion) {
    }

    public record Timestamps(Optional<Instant> createdAt, Optional<Instant> finishedAt) {
        public Timestamps {
            Objects.requireNonNull(createdAt, "createdAt");
            Objects.requireNonNull(finishedAt, "finishedAt");
        }
    }
}
