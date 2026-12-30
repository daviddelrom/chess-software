package es.ulpgc.is2.chess.infrastructure;

import es.ulpgc.is2.chess.application.RoomRepository;
import es.ulpgc.is2.chess.domain.Room;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class SqliteRoomRepository implements RoomRepository {
    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS rooms (
                room_code TEXT PRIMARY KEY,
                payload TEXT NOT NULL
            )
            """;

    private final String jdbcUrl;
    private final RoomJsonCodec codec = new RoomJsonCodec();

    public SqliteRoomRepository(Path databasePath) {
        Objects.requireNonNull(databasePath, "databasePath");
        var absolutePath = databasePath.toAbsolutePath().normalize();
        createParentDirectory(absolutePath);
        jdbcUrl = "jdbc:sqlite:" + absolutePath;
        initializeSchema();
    }

    @Override
    public boolean saveIfAbsent(Room room) {
        Objects.requireNonNull(room, "room");
        var sql = "INSERT INTO rooms (room_code, payload) VALUES (?, ?) ON CONFLICT(room_code) DO NOTHING";
        try (var connection = openConnection();
                var statement = connection.prepareStatement(sql)) {
            statement.setString(1, room.roomCode());
            statement.setString(2, codec.encode(room));
            return statement.executeUpdate() == 1;
        } catch (SQLException exception) {
            throw repositoryFailure("Could not save room", exception);
        }
    }

    @Override
    public Optional<Room> findByCode(String roomCode) {
        Objects.requireNonNull(roomCode, "roomCode");
        try (var connection = openConnection();
                var statement = connection.prepareStatement(
                        "SELECT payload FROM rooms WHERE room_code = ?")) {
            statement.setString(1, roomCode);
            try (var resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                return Optional.of(decodePayload(resultSet.getString("payload")));
            }
        } catch (SQLException exception) {
            throw repositoryFailure("Could not read room", exception);
        }
    }

    @Override
    public List<Room> findAll() {
        var rooms = new ArrayList<Room>();
        try (var connection = openConnection();
                var statement = connection.prepareStatement(
                        "SELECT payload FROM rooms ORDER BY room_code");
                var resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                rooms.add(decodePayload(resultSet.getString("payload")));
            }
            return List.copyOf(rooms);
        } catch (SQLException exception) {
            throw repositoryFailure("Could not list rooms", exception);
        }
    }

    @Override
    public boolean replaceIfUnchanged(Room previous, Room updated) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(updated, "updated");
        if (!previous.roomCode().equals(updated.roomCode())) {
            throw new IllegalArgumentException("Room code cannot change during replacement");
        }
        var sql = "UPDATE rooms SET payload = ? WHERE room_code = ? AND payload = ?";
        try (var connection = openConnection();
                var statement = connection.prepareStatement(sql)) {
            statement.setString(1, codec.encode(updated));
            statement.setString(2, previous.roomCode());
            statement.setString(3, codec.encode(previous));
            return statement.executeUpdate() == 1;
        } catch (SQLException exception) {
            throw repositoryFailure("Could not replace room", exception);
        }
    }

    private void createParentDirectory(Path databasePath) {
        var parent = databasePath.getParent();
        if (parent == null) {
            return;
        }
        try {
            Files.createDirectories(parent);
        } catch (IOException exception) {
            throw new RoomRepositoryException("Could not create SQLite database directory", exception);
        }
    }

    private void initializeSchema() {
        try (var connection = openConnection();
                var statement = connection.createStatement()) {
            statement.execute(CREATE_TABLE_SQL);
        } catch (SQLException exception) {
            throw repositoryFailure("Could not initialize SQLite room storage", exception);
        }
    }

    private Connection openConnection() throws SQLException {
        var connection = DriverManager.getConnection(jdbcUrl);
        try (var statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000");
            return connection;
        } catch (SQLException exception) {
            connection.close();
            throw exception;
        }
    }

    private Room decodePayload(String payload) {
        try {
            return codec.decode(payload);
        } catch (IllegalArgumentException exception) {
            throw new RoomRepositoryException("Stored room data could not be decoded", exception);
        }
    }

    private RoomRepositoryException repositoryFailure(String message, SQLException cause) {
        return new RoomRepositoryException(message, cause);
    }
}
