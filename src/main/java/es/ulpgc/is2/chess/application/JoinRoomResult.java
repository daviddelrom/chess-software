package es.ulpgc.is2.chess.application;

public sealed interface JoinRoomResult permits RoomJoined, RoomNotFound, RoomFull, InvalidInput {
}
