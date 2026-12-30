package es.ulpgc.is2.chess.infrastructure;

public final class RoomRepositoryException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public RoomRepositoryException(String message, Throwable cause) {
        super(message, cause);
    }
}
