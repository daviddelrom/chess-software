package es.ulpgc.is2.chess;

import es.ulpgc.is2.chess.application.RoomService;
import es.ulpgc.is2.chess.application.SecureRoomIdGenerator;
import es.ulpgc.is2.chess.infrastructure.SqliteRoomRepository;
import es.ulpgc.is2.chess.infrastructure.http.RoomHttpApi;
import java.nio.file.Path;

public final class ChessApplication {
    private ChessApplication() {
    }

    public static void main(String[] args) {
        var repository = new SqliteRoomRepository(Path.of("data", "chess.db"));
        var roomService = new RoomService(repository, new SecureRoomIdGenerator());
        RoomHttpApi.create(roomService).start(8080);
    }
}
