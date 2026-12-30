package es.ulpgc.is2.chess.domain;

import java.util.Objects;
import java.util.Optional;

public record GameOutcome(
        GameStatus status,
        Optional<GameResult> result,
        Optional<GameOutcomeCause> cause) {
    public GameOutcome {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(cause, "cause");
        if (status == GameStatus.ACTIVE && (result.isPresent() || cause.isPresent())) {
            throw new IllegalArgumentException("An active game cannot have a result or cause");
        }
        if (status == GameStatus.FINISHED && (result.isEmpty() || cause.isEmpty())) {
            throw new IllegalArgumentException("A finished game must have a result and cause");
        }
    }

    public static GameOutcome active() {
        return new GameOutcome(GameStatus.ACTIVE, Optional.empty(), Optional.empty());
    }

    public static GameOutcome finished(GameResult result, GameOutcomeCause cause) {
        return new GameOutcome(
                GameStatus.FINISHED,
                Optional.of(Objects.requireNonNull(result, "result")),
                Optional.of(Objects.requireNonNull(cause, "cause")));
    }
}
