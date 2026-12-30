package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.GameOutcomeCause;
import es.ulpgc.is2.chess.domain.GameResult;
import es.ulpgc.is2.chess.domain.GameStatus;
import es.ulpgc.is2.chess.domain.IllegalMoveReason;
import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.PieceType;
import es.ulpgc.is2.chess.domain.Square;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoveServiceTest {
    @Test
    void acceptsLegalMoveAndRecordsPositionAndPlyTogether() {
        var fixture = new RoomServiceFixture();

        var result = fixture.service.playMove(
                fixture.created.roomCode(),
                fixture.created.playerSessionId(),
                move("e2", "e4"));

        var state = assertInstanceOf(RoomState.class, result);
        assertEquals(1, state.moveHistory().size());
        assertEquals(1, state.moveHistory().getFirst().ply());
        assertEquals(move("e2", "e4"), state.moveHistory().getFirst().move());
        assertEquals(PieceType.PAWN, state.position().pieceAt(square("e4")).orElseThrow().type());
        assertEquals(PieceColor.BLACK, state.sideToMove());
        assertEquals(GameStatus.ACTIVE, state.outcome().status());
        assertEquals(state.moveHistory(), fixture.storedRoom().moveHistory());
        assertEquals(state.position(), fixture.storedRoom().position());
    }

    @Test
    void rejectsMoveOutOfTurnWithoutChangingTheRoom() {
        var fixture = new RoomServiceFixture();
        var before = fixture.storedRoom();

        var result = fixture.service.playMove(
                fixture.created.roomCode(),
                fixture.joined.orElseThrow().playerSessionId(),
                move("e7", "e5"));

        assertInstanceOf(NotYourTurn.class, result);
        assertEquals(before, fixture.storedRoom());
    }

    @Test
    void rejectsIllegalMoveWithoutChangingPositionOrHistory() {
        var fixture = new RoomServiceFixture();
        var before = fixture.storedRoom();

        var result = fixture.service.playMove(
                fixture.created.roomCode(),
                fixture.created.playerSessionId(),
                move("e2", "e5"));

        var invalidMove = assertInstanceOf(InvalidMove.class, result);
        assertEquals(IllegalMoveReason.ILLEGAL_MOVEMENT, invalidMove.reason());
        assertEquals(before, fixture.storedRoom());
    }

    @Test
    void rejectsUnknownRoomAndInvalidSession() {
        var fixture = new RoomServiceFixture();

        assertInstanceOf(
                RoomNotFound.class,
                fixture.service.playMove("Z9Y8X7", "white-session", move("e2", "e4")));
        assertInstanceOf(
                InvalidSession.class,
                fixture.service.playMove(
                        fixture.created.roomCode(),
                        "unknown-session",
                        move("e2", "e4")));
    }

    @Test
    void retriesAfterConcurrentMoveAndDoesNotOverwriteItsState() {
        var fixture = new RoomServiceFixture();
        fixture.forceNextMoveConflict(move("e2", "e4"));

        var result = fixture.service.playMove(
                fixture.created.roomCode(),
                fixture.created.playerSessionId(),
                move("d2", "d4"));

        assertInstanceOf(NotYourTurn.class, result);
        assertEquals(1, fixture.storedRoom().moveHistory().size());
        assertEquals(move("e2", "e4"), fixture.storedRoom().moveHistory().getFirst().move());
        assertEquals(PieceColor.BLACK, fixture.storedRoom().position().sideToMove());
    }

    @Test
    void automaticCheckmateFinishesTheRoomAndRejectsLaterMoves() {
        var fixture = new RoomServiceFixture();
        play(fixture, "white-session", "f2", "f3");
        play(fixture, "black-session", "e7", "e5");
        play(fixture, "white-session", "g2", "g4");

        var finalMove = fixture.service.playMove(
                fixture.created.roomCode(),
                "black-session",
                move("d8", "h4"));

        var finalState = assertInstanceOf(RoomState.class, finalMove);
        assertEquals(GameStatus.FINISHED, finalState.outcome().status());
        assertEquals(GameResult.BLACK_WINS, finalState.outcome().result().orElseThrow());
        assertEquals(GameOutcomeCause.CHECKMATE, finalState.outcome().cause().orElseThrow());
        var storedRoom = fixture.storedRoom();
        assertTrue(storedRoom.createdAt().isPresent());
        assertTrue(storedRoom.finishedAt().isPresent());
        assertFalse(storedRoom.finishedAt().orElseThrow()
                .isBefore(storedRoom.createdAt().orElseThrow()));
        assertInstanceOf(
                GameFinished.class,
                fixture.service.playMove(
                        fixture.created.roomCode(),
                        "white-session",
                        move("e2", "e4")));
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
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }
}
