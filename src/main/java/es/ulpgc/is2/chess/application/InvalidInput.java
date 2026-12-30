package es.ulpgc.is2.chess.application;

import java.util.Objects;

public record InvalidInput(InvalidInputReason reason)
        implements CreateRoomResult, JoinRoomResult {
    public InvalidInput {
        Objects.requireNonNull(reason, "reason");
    }
}
