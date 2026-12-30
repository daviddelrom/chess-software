package es.ulpgc.is2.chess.application;

public interface RoomIdGenerator {
    String nextRoomCode();

    String nextGameId();

    String nextPlayerSessionId();
}
