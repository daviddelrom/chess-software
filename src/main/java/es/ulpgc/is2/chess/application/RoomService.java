package es.ulpgc.is2.chess.application;

import es.ulpgc.is2.chess.domain.PieceColor;
import es.ulpgc.is2.chess.domain.Room;
import es.ulpgc.is2.chess.domain.RoomPlayer;
import es.ulpgc.is2.chess.domain.RoomStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

public final class RoomService {
    private static final int MAX_ROOM_CODE_ATTEMPTS = 10;
    private static final int MAX_ALIAS_CODE_POINTS = 32;
    private static final Pattern ROOM_CODE_PATTERN = Pattern.compile("[A-Z0-9]{6}");

    private final RoomRepository repository;
    private final RoomIdGenerator idGenerator;

    public RoomService(RoomRepository repository, RoomIdGenerator idGenerator) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.idGenerator = Objects.requireNonNull(idGenerator, "idGenerator");
    }

    public CreateRoomResult createRoom(String alias) {
        var normalizedAlias = normalizeAlias(alias);
        var validationError = validateAlias(normalizedAlias);
        if (validationError.isPresent()) {
            return validationError.orElseThrow();
        }
        var aliasValue = normalizedAlias.orElseThrow();

        for (int attempt = 0; attempt < MAX_ROOM_CODE_ATTEMPTS; attempt++) {
            var roomCode = idGenerator.nextRoomCode();
            if (!isRoomCode(roomCode)) {
                throw new IllegalStateException("Room ID generator produced an invalid room code");
            }
            var gameId = requireGeneratedId(idGenerator.nextGameId(), "game ID");
            var sessionId = requireGeneratedId(idGenerator.nextPlayerSessionId(), "player session ID");
            var host = new RoomPlayer(aliasValue, sessionId, PieceColor.WHITE);
            var room = Room.waiting(roomCode, gameId, host);
            if (repository.saveIfAbsent(room)) {
                return new RoomCreated(roomCode, gameId, sessionId, PieceColor.WHITE);
            }
        }
        throw new IllegalStateException(
                "Could not generate an unused room code after " + MAX_ROOM_CODE_ATTEMPTS + " attempts");
    }

    public List<RoomSummary> listOpenRooms() {
        return repository.findAll().stream()
                .filter(room -> room.status() == RoomStatus.WAITING)
                .sorted(Comparator.comparing(Room::roomCode))
                .map(room -> new RoomSummary(
                        room.roomCode(),
                        room.players().getFirst().alias(),
                        1))
                .toList();
    }

    public JoinRoomResult joinRoom(String roomCode, String alias) {
        var normalizedCode = normalizeRoomCode(roomCode);
        if (normalizedCode.isEmpty()) {
            return new InvalidInput(roomCode == null || roomCode.isBlank()
                    ? InvalidInputReason.ROOM_CODE_REQUIRED
                    : InvalidInputReason.ROOM_CODE_INVALID);
        }
        var normalizedAlias = normalizeAlias(alias);
        var validationError = validateAlias(normalizedAlias);
        if (validationError.isPresent()) {
            return validationError.orElseThrow();
        }
        var aliasValue = normalizedAlias.orElseThrow();

        var code = normalizedCode.orElseThrow();
        var room = repository.findByCode(code);
        if (room.isEmpty()) {
            return new RoomNotFound(code);
        }
        var currentRoom = room.orElseThrow();
        if (currentRoom.status() != RoomStatus.WAITING) {
            return new RoomFull(code);
        }

        var sessionId = requireGeneratedId(idGenerator.nextPlayerSessionId(), "player session ID");
        var guest = new RoomPlayer(aliasValue, sessionId, PieceColor.BLACK);
        while (true) {
            var joinedRoom = currentRoom.join(guest);
            if (repository.replaceIfUnchanged(currentRoom, joinedRoom)) {
                return new RoomJoined(
                        code,
                        joinedRoom.gameId(),
                        sessionId,
                        PieceColor.BLACK);
            }
            var latestRoom = repository.findByCode(code);
            if (latestRoom.isEmpty()) {
                return new RoomNotFound(code);
            }
            currentRoom = latestRoom.orElseThrow();
            if (currentRoom.status() != RoomStatus.WAITING) {
                return new RoomFull(code);
            }
        }
    }

    private Optional<String> normalizeAlias(String alias) {
        if (alias == null) {
            return Optional.empty();
        }
        var normalized = alias.strip();
        return normalized.isEmpty() ? Optional.empty() : Optional.of(normalized);
    }

    private Optional<InvalidInput> validateAlias(Optional<String> normalizedAlias) {
        if (normalizedAlias.isEmpty()) {
            return Optional.of(new InvalidInput(InvalidInputReason.ALIAS_REQUIRED));
        }
        var alias = normalizedAlias.orElseThrow();
        if (alias.codePointCount(0, alias.length()) > MAX_ALIAS_CODE_POINTS) {
            return Optional.of(new InvalidInput(InvalidInputReason.ALIAS_TOO_LONG));
        }
        return Optional.empty();
    }

    private Optional<String> normalizeRoomCode(String roomCode) {
        if (roomCode == null || roomCode.isBlank()) {
            return Optional.empty();
        }
        var normalized = roomCode.strip().toUpperCase(Locale.ROOT);
        return isRoomCode(normalized) ? Optional.of(normalized) : Optional.empty();
    }

    private boolean isRoomCode(String roomCode) {
        return roomCode != null && ROOM_CODE_PATTERN.matcher(roomCode).matches();
    }

    private String requireGeneratedId(String value, String idName) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Room ID generator produced an empty " + idName);
        }
        return value;
    }
}
