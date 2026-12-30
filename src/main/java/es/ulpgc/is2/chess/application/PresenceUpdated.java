package es.ulpgc.is2.chess.application;

import java.util.Objects;
import java.util.Optional;

public record PresenceUpdated(Optional<PlayerPresence> opponentPresence)
        implements RoomOperationResult {
    public PresenceUpdated {
        Objects.requireNonNull(opponentPresence, "opponentPresence");
    }
}
