package es.ulpgc.is2.chess;

import io.javalin.Javalin;

public final class ChessApplication {
    private ChessApplication() {
    }

    public static void main(String[] args) {
        Javalin.create().start(8080);
    }
}
