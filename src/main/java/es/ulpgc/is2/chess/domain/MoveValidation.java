package es.ulpgc.is2.chess.domain;

public sealed interface MoveValidation permits LegalMove, IllegalMove {
}
