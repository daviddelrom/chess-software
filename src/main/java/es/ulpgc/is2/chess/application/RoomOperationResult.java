package es.ulpgc.is2.chess.application;

public sealed interface RoomOperationResult permits
        RoomState,
        RoomNotFound,
        GameNotFound,
        GameHistory,
        InvalidSession,
        GameNotStarted,
        GameFinished,
        NotYourTurn,
        InvalidMove,
        DrawOfferAlreadyPending,
        NoPendingDrawOffer,
        NotDrawOfferRecipient,
        PresenceUpdated {
}
