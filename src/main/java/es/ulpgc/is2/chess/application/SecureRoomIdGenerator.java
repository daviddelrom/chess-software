package es.ulpgc.is2.chess.application;

import java.security.SecureRandom;
import java.util.Objects;
import java.util.UUID;

public final class SecureRoomIdGenerator implements RoomIdGenerator {
    private static final String ROOM_CODE_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final int ROOM_CODE_LENGTH = 6;

    private final SecureRandom random;

    public SecureRoomIdGenerator() {
        this(new SecureRandom());
    }

    SecureRoomIdGenerator(SecureRandom random) {
        this.random = Objects.requireNonNull(random, "random");
    }

    @Override
    public String nextRoomCode() {
        var code = new StringBuilder(ROOM_CODE_LENGTH);
        for (int index = 0; index < ROOM_CODE_LENGTH; index++) {
            code.append(ROOM_CODE_ALPHABET.charAt(random.nextInt(ROOM_CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    @Override
    public String nextGameId() {
        return UUID.randomUUID().toString();
    }

    @Override
    public String nextPlayerSessionId() {
        return UUID.randomUUID().toString();
    }
}
