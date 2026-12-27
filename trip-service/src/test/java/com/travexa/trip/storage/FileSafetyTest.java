package com.travexa.trip.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class FileSafetyTest {

    @TempDir
    Path tempDir;

    @Test
    void recognizesValidFileSignatures() {
        assertThat(FileSafety.matchesSignature("pdf",
                new byte[]{'%', 'P', 'D', 'F'})).isTrue();

        assertThat(FileSafety.matchesSignature("png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G'})).isTrue();

        assertThat(FileSafety.matchesSignature("jpg",
                new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})).isTrue();
    }

    @Test
    void rejectsInvalidAndUnknownSignatures() {
        assertThat(FileSafety.matchesSignature("pdf",
                new byte[]{'M', 'Z', 0, 0})).isFalse();

        assertThat(FileSafety.matchesSignature("exe",
                new byte[]{'M', 'Z'})).isFalse();

        assertThat(FileSafety.matchesSignature(null,
                new byte[]{'%','P','D','F'})).isFalse();
    }

    @Test
    void blocksPathTraversal() {
        assertThatThrownBy(() ->
                FileSafety.resolveInside(tempDir, "..", "outside.txt"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allowsPathsInsideStorageRoot() {
        Path root = tempDir.toAbsolutePath().normalize();

        Path resolved = FileSafety.resolveInside(
                root,
                "trip-1",
                "ticket.pdf"
        );

        assertThat(resolved.normalize().toString())
                .startsWith(root.toString() + java.io.File.separator);

        assertThat(resolved).isEqualTo(
                root.resolve("trip-1").resolve("ticket.pdf")
        );
    }

    @Test
    void sanitizesDisplayNames() {
        assertThat(FileSafety.displayName("../../my ticket.pdf"))
                .isEqualTo("my ticket.pdf");

        assertThat(FileSafety.displayName(null))
                .isEqualTo("document");

        assertThat(FileSafety.displayName(" "))
                .isEqualTo("document");
    }

    @Test
    void limitsDisplayNameLength() {
        String longName = "a".repeat(150) + ".pdf";

        assertThat(FileSafety.displayName(longName))
                .hasSize(120);
    }
}