package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.Move;
import java.util.List;

public record LegalMoves(List<Move> moves) implements RoomOperationResult {
    public LegalMoves {
        moves = List.copyOf(moves);
    }
}
