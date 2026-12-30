package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.GameOutcomeCause;
import es.ulpgc.is2.chess.domain.GameResult;
import es.ulpgc.is2.chess.domain.GameStatus;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.DrawResponse;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Square;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DrawOfferTest {
    @Test
    void offersDrawAndExposesTheOfferingSide() {
        var fixture = new RoomServiceFixture();

        var result = fixture.service.offerDraw(
                fixture.created.roomCode(),
                fixture.created.playerSessionId());

        var state = assertInstanceOf(RoomState.class, result);
        assertEquals(PieceColor.WHITE, state.pendingDrawOfferFrom().orElseThrow());
    }

    @Test
    void preventsASecondPendingDrawOffer() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());

        assertInstanceOf(
                DrawOfferAlreadyPending.class,
                fixture.service.offerDraw(
                        fixture.created.roomCode(),
                        fixture.joined.orElseThrow().playerSessionId()));
    }

    @Test
    void onlyTheOtherPlayerMayRespondToAnOffer() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());

        assertInstanceOf(
                NotDrawOfferRecipient.class,
                fixture.service.respondToDrawOffer(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId(),
                        DrawResponse.ACCEPT));
    }

    @Test
    void acceptanceFinishesTheGameAsDrawByAgreement() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());

        var result = fixture.service.respondToDrawOffer(
                fixture.created.roomCode(),
                fixture.joined.orElseThrow().playerSessionId(),
                DrawResponse.ACCEPT);

        var state = assertInstanceOf(RoomState.class, result);
        assertEquals(GameStatus.FINISHED, state.outcome().status());
        assertEquals(GameResult.DRAW, state.outcome().result().orElseThrow());
        assertEquals(GameOutcomeCause.AGREEMENT, state.outcome().cause().orElseThrow());
        assertTrue(state.pendingDrawOfferFrom().isEmpty());
    }

    @Test
    void rejectionClearsOfferAndKeepsGameActive() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());

        var result = fixture.service.respondToDrawOffer(
                fixture.created.roomCode(),
                fixture.joined.orElseThrow().playerSessionId(),
                DrawResponse.REJECT);

        var state = assertInstanceOf(RoomState.class, result);
        assertEquals(GameStatus.ACTIVE, state.outcome().status());
        assertTrue(state.pendingDrawOfferFrom().isEmpty());
    }

    @Test
    void legalMoveByRecipientRejectsAndClearsPendingOffer() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());
        var offererMove = fixture.service.playMove(
                fixture.created.roomCode(),
                "white-session",
                move("e2", "e4"));
        assertEquals(
                PieceColor.WHITE,
                assertInstanceOf(RoomState.class, offererMove).pendingDrawOfferFrom().orElseThrow());

        var result = fixture.service.playMove(
                fixture.created.roomCode(),
                "black-session",
                move("e7", "e5"));

        var state = assertInstanceOf(RoomState.class, result);
        assertTrue(state.pendingDrawOfferFrom().isEmpty());
        assertEquals(GameStatus.ACTIVE, state.outcome().status());
    }

    @Test
    void requiresAnExistingOfferAndRejectsUnknownRoomsOrSessions() {
        var fixture = new RoomServiceFixture();

        assertInstanceOf(
                NoPendingDrawOffer.class,
                fixture.service.respondToDrawOffer(
                        fixture.created.roomCode(),
                        fixture.joined.orElseThrow().playerSessionId(),
                        DrawResponse.REJECT));
        assertInstanceOf(
                RoomNotFound.class,
                fixture.service.offerDraw("Z9Y8X7", "white-session"));
        assertInstanceOf(
                InvalidSession.class,
                fixture.service.offerDraw(fixture.created.roomCode(), "unknown-session"));
    }

    @Test
    void completedGameCannotReceiveDrawOffersOrResponses() {
        var fixture = new RoomServiceFixture();
        fixture.service.offerDraw(fixture.created.roomCode(), fixture.created.playerSessionId());
        fixture.service.respondToDrawOffer(
                fixture.created.roomCode(),
                fixture.joined.orElseThrow().playerSessionId(),
                DrawResponse.ACCEPT);

        assertInstanceOf(
                GameFinished.class,
                fixture.service.offerDraw(
                        fixture.created.roomCode(),
                        fixture.joined.orElseThrow().playerSessionId()));
        assertInstanceOf(
                GameFinished.class,
                fixture.service.respondToDrawOffer(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId(),
                        DrawResponse.REJECT));
    }

    private static void play(RoomServiceFixture fixture, String sessionId, String from, String to) {
        assertInstanceOf(
                RoomState.class,
                fixture.service.playMove(fixture.created.roomCode(), sessionId, move(from, to)));
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(
                coordinate.charAt(0),
                Character.digit(coordinate.charAt(1), 10));
    }
}
