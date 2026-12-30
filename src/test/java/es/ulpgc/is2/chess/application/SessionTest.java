package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.Move;
import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Square;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionTest {
    @Test
    void opponentRemainsOnlineBeforeTenSecondsAndIsDisconnectedAtTheBoundary() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock);

        clock.advanceSeconds(9);
        var online = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
        assertEquals(PlayerPresence.ONLINE, online.opponentPresence().orElseThrow());

        clock.advanceSeconds(1);
        var disconnected = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
        assertEquals(PlayerPresence.DISCONNECTED, disconnected.opponentPresence().orElseThrow());
    }

    @Test
    void heartbeatRefreshesPresenceAndDoesNotChangeTheGame() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock);
        var move = move("e2", "e4");
        var moved = assertInstanceOf(
                RoomState.class,
                fixture.service.playMove(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId(),
                        move));
        clock.advanceSeconds(10);

        assertInstanceOf(
                PresenceUpdated.class,
                fixture.service.heartbeat(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
        var resumedState = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.joined.orElseThrow().playerSessionId()));

        assertEquals(PlayerPresence.ONLINE, resumedState.opponentPresence().orElseThrow());
        assertEquals(moved.position(), resumedState.position());
        assertEquals(moved.moveHistory(), resumedState.moveHistory());
        assertEquals(moved.outcome(), resumedState.outcome());
    }

    @Test
    void existingSessionCanResumeAfterLongAbsenceWithoutLosingRoomOrGame() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock);
        var moved = assertInstanceOf(
                RoomState.class,
                fixture.service.playMove(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId(),
                        move("e2", "e4")));
        clock.advanceSeconds(60);

        var resumed = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));

        assertEquals(fixture.created.roomCode(), resumed.roomCode());
        assertEquals(moved.position(), resumed.position());
        assertEquals(moved.moveHistory(), resumed.moveHistory());
        assertEquals(PlayerPresence.DISCONNECTED, resumed.opponentPresence().orElseThrow());
        assertInstanceOf(
                PresenceUpdated.class,
                fixture.service.heartbeat(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
    }

    @Test
    void waitingRoomHasNoOpponentPresenceAndCanBeReadByItsHost() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock, false);

        var state = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));

        assertTrue(state.opponentPresence().isEmpty());
    }

    @Test
    void oneSecondHeartbeatsKeepThePlayerOnline() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock);

        for (int second = 0; second < 10; second++) {
            clock.advanceSeconds(1);
            assertInstanceOf(
                    PresenceUpdated.class,
                    fixture.service.heartbeat(
                            fixture.created.roomCode(),
                            fixture.joined.orElseThrow().playerSessionId()));
        }

        var state = assertInstanceOf(
                RoomState.class,
                fixture.service.getRoomState(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
        assertEquals(PlayerPresence.ONLINE, state.opponentPresence().orElseThrow());
    }

    @Test
    void staleWaitingHostIsHiddenFromPublicListButRoomIsRetained() {
        var clock = new MutableClock(Instant.parse("2026-12-30T12:00:00Z"));
        var fixture = new RoomServiceFixture(clock, false);
        clock.advanceSeconds(10);

        assertTrue(fixture.service.listOpenRooms().isEmpty());
        assertEquals(1, fixture.storedRoomCount());

        assertInstanceOf(
                PresenceUpdated.class,
                fixture.service.heartbeat(
                        fixture.created.roomCode(),
                        fixture.created.playerSessionId()));
        assertEquals(1, fixture.service.listOpenRooms().size());
    }

    @Test
    void rejectsUnknownRoomAndUnknownSessionForHeartbeatAndResume() {
        var fixture = new RoomServiceFixture(new MutableClock(Instant.parse("2026-12-30T12:00:00Z")));

        assertInstanceOf(
                RoomNotFound.class,
                fixture.service.heartbeat("Z9Y8X7", fixture.created.playerSessionId()));
        assertInstanceOf(
                InvalidSession.class,
                fixture.service.heartbeat(fixture.created.roomCode(), "unknown-session"));
        assertInstanceOf(
                InvalidSession.class,
                fixture.service.getRoomState(fixture.created.roomCode(), "unknown-session"));
    }

    private static Move move(String from, String to) {
        return new Move(square(from), square(to));
    }

    private static Square square(String coordinate) {
        return new Square(coordinate.charAt(0), Character.digit(coordinate.charAt(1), 10));
    }

    private static final class MutableClock extends Clock {
        private Instant currentInstant;

        private MutableClock(Instant currentInstant) {
            this.currentInstant = currentInstant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            if (!ZoneOffset.UTC.equals(zone)) {
                throw new IllegalArgumentException("Only UTC is supported by this test clock");
            }
            return this;
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }

        private void advanceSeconds(long seconds) {
            currentInstant = currentInstant.plusSeconds(seconds);
        }
    }
}
