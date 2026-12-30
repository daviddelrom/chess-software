package es.ulpgc.is2.chess;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectBootstrapTest {
    @Test
    void backendEntryPointIsAvailable() {
        assertTrue(Files.isRegularFile(
                Path.of("target/classes/es/ulpgc/is2/chess/ChessApplication.class")));
    }

    @Test
    void frontendHasAStaticLandingPage() {
        assertTrue(Files.isRegularFile(Path.of("frontend", "index.html")));
    }
}
