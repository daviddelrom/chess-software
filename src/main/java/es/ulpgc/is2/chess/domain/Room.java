package es.ulpgc.is2.chess.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record Room(
        String roomCode,
        String gameId,
        RoomStatus status,
        List<RoomPlayer> players,
        BoardPosition position,
        List<MoveRecord> moveHistory,
        GameOutcome outcome,
        Optional<PieceColor> pendingDrawOfferFrom,
        Optional<Instant> createdAt,
        Optional<Instant> finishedAt) {
    public Room {
        requireText(roomCode, "roomCode");
        requireText(gameId, "gameId");
        Objects.requireNonNull(status, "status");
        players = List.copyOf(Objects.requireNonNull(players, "players"));
        Objects.requireNonNull(position, "position");
        moveHistory = List.copyOf(Objects.requireNonNull(moveHistory, "moveHistory"));
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(pendingDrawOfferFrom, "pendingDrawOfferFrom");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(finishedAt, "finishedAt");
        if (createdAt.isPresent()
                && finishedAt.filter(at -> at.isBefore(createdAt.orElseThrow())).isPresent()) {
            throw new IllegalArgumentException("A game cannot finish before it is created");
        }
        if (finishedAt.isPresent() && status != RoomStatus.FINISHED) {
            throw new IllegalArgumentException("Only a finished game can have a finish timestamp");
        }
        if (players.size() < 1 || players.size() > 2) {
            throw new IllegalArgumentException("A room must contain one or two players");
        }
        if (players.getFirst().side() != PieceColor.WHITE) {
            throw new IllegalArgumentException("The room host must play white");
        }
        if (players.size() == 1 && status != RoomStatus.WAITING) {
            throw new IllegalArgumentException("A room with one player must be waiting");
        }
        if (players.size() == 2
                && ((status != RoomStatus.PLAYING && status != RoomStatus.FINISHED)
                        || players.get(1).side() != PieceColor.BLACK)) {
            throw new IllegalArgumentException("A room with two players must be playing or finished");
        }
        if ((status == RoomStatus.FINISHED) != (outcome.status() == GameStatus.FINISHED)) {
            throw new IllegalArgumentException("Room and game outcome status must match");
        }
        if (status != RoomStatus.PLAYING && pendingDrawOfferFrom.isPresent()) {
            throw new IllegalArgumentException("Only a playing room can have a draw offer");
        }
        if (pendingDrawOfferFrom.isPresent()
                && players.stream().noneMatch(player -> player.side() == pendingDrawOfferFrom.orElseThrow())) {
            throw new IllegalArgumentException("Draw offer must belong to a room player");
        }
        if (players.stream().map(RoomPlayer::playerSessionId).distinct().count() != players.size()) {
            throw new IllegalArgumentException("Room player sessions must be unique");
        }
    }

    public static Room waiting(String roomCode, String gameId, RoomPlayer host) {
        Objects.requireNonNull(host, "host");
        if (host.side() != PieceColor.WHITE) {
            throw new IllegalArgumentException("The room host must play white");
        }
        return new Room(
                roomCode,
                gameId,
                RoomStatus.WAITING,
                List.of(host.recordHeartbeat(Instant.EPOCH)),
                BoardPosition.initial(),
                List.of(),
                GameOutcome.active(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }

    public static Room waiting(
            String roomCode,
            String gameId,
            RoomPlayer host,
            Instant heartbeatAt) {
        Objects.requireNonNull(host, "host");
        Objects.requireNonNull(heartbeatAt, "heartbeatAt");
        if (host.side() != PieceColor.WHITE) {
            throw new IllegalArgumentException("The room host must play white");
        }
        return new Room(
                roomCode,
                gameId,
                RoomStatus.WAITING,
                List.of(host.recordHeartbeat(heartbeatAt)),
                BoardPosition.initial(),
                List.of(),
                GameOutcome.active(),
                Optional.empty(),
                Optional.of(heartbeatAt),
                Optional.empty());
    }

    public Room join(RoomPlayer guest) {
        Objects.requireNonNull(guest, "guest");
        if (status != RoomStatus.WAITING) {
            throw new IllegalStateException("Only a waiting room can be joined");
        }
        if (guest.side() != PieceColor.BLACK) {
            throw new IllegalArgumentException("The guest must play black");
        }
        return new Room(
                roomCode,
                gameId,
                RoomStatus.PLAYING,
                List.of(players.getFirst(), guest),
                BoardPosition.initial(),
                List.of(),
                GameOutcome.active(),
                Optional.empty(),
                createdAt,
                Optional.empty());
    }

    public Room recordHeartbeat(String playerSessionId, Instant heartbeatAt) {
        Objects.requireNonNull(playerSessionId, "playerSessionId");
        Objects.requireNonNull(heartbeatAt, "heartbeatAt");
        var updatedPlayers = new ArrayList<>(players);
        for (int index = 0; index < updatedPlayers.size(); index++) {
            var player = updatedPlayers.get(index);
            if (player.playerSessionId().equals(playerSessionId)) {
                updatedPlayers.set(index, player.recordHeartbeat(heartbeatAt));
                return new Room(
                        roomCode,
                        gameId,
                        status,
                        updatedPlayers,
                        position,
                        moveHistory,
                        outcome,
                        pendingDrawOfferFrom,
                        createdAt,
                        finishedAt);
            }
        }
        throw new IllegalArgumentException("Player session does not belong to this room");
    }

    public Room recordMove(
            Move move,
            BoardPosition resultingPosition,
            GameOutcome resultingOutcome,
            Instant recordedAt) {
        Objects.requireNonNull(move, "move");
        Objects.requireNonNull(resultingPosition, "resultingPosition");
        Objects.requireNonNull(resultingOutcome, "resultingOutcome");
        Objects.requireNonNull(recordedAt, "recordedAt");
        if (status != RoomStatus.PLAYING || outcome.status() != GameStatus.ACTIVE) {
            throw new IllegalStateException("Moves can only be recorded in an active game");
        }
        if (resultingPosition.sideToMove() != position.sideToMove().opposite()) {
            throw new IllegalArgumentException("A move must change the side to move");
        }

        var updatedHistory = new ArrayList<>(moveHistory);
        updatedHistory.add(new MoveRecord(updatedHistory.size() + 1, move, resultingPosition));
        var updatedStatus = resultingOutcome.status() == GameStatus.FINISHED
                ? RoomStatus.FINISHED
                : RoomStatus.PLAYING;
        var updatedOffer = pendingDrawOfferFrom
                .filter(offeringSide -> offeringSide == position.sideToMove());
        return new Room(
                roomCode,
                gameId,
                updatedStatus,
                players,
                resultingPosition,
                updatedHistory,
                resultingOutcome,
                updatedStatus == RoomStatus.PLAYING ? updatedOffer : Optional.empty(),
                createdAt,
                updatedStatus == RoomStatus.FINISHED ? Optional.of(recordedAt) : finishedAt);
    }

    public Room offerDraw(PieceColor offeringSide) {
        Objects.requireNonNull(offeringSide, "offeringSide");
        if (status != RoomStatus.PLAYING || outcome.status() != GameStatus.ACTIVE) {
            throw new IllegalStateException("Draws can only be offered in an active game");
        }
        if (pendingDrawOfferFrom.isPresent()) {
            throw new IllegalStateException("A draw offer is already pending");
        }
        if (players.stream().noneMatch(player -> player.side() == offeringSide)) {
            throw new IllegalArgumentException("Only a room player can offer a draw");
        }
        return new Room(
                roomCode,
                gameId,
                status,
                players,
                position,
                moveHistory,
                outcome,
                Optional.of(offeringSide),
                createdAt,
                finishedAt);
    }

    public Room respondToDrawOffer(PieceColor respondingSide, DrawResponse response, Instant respondedAt) {
        Objects.requireNonNull(respondingSide, "respondingSide");
        Objects.requireNonNull(response, "response");
        Objects.requireNonNull(respondedAt, "respondedAt");
        var offeringSide = pendingDrawOfferFrom.orElseThrow(
                () -> new IllegalStateException("No draw offer is pending"));
        if (respondingSide == offeringSide) {
            throw new IllegalArgumentException("The offering player cannot respond to their own offer");
        }
        if (players.stream().noneMatch(player -> player.side() == respondingSide)) {
            throw new IllegalArgumentException("Only a room player can respond to a draw offer");
        }
        var accepted = response == DrawResponse.ACCEPT;
        var updatedOutcome = accepted
                ? GameOutcome.finished(GameResult.DRAW, GameOutcomeCause.AGREEMENT)
                : outcome;
        return new Room(
                roomCode,
                gameId,
                accepted ? RoomStatus.FINISHED : RoomStatus.PLAYING,
                players,
                position,
                moveHistory,
                updatedOutcome,
                Optional.empty(),
                createdAt,
                accepted ? Optional.of(respondedAt) : finishedAt);
    }

    private static void requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
    }
}
