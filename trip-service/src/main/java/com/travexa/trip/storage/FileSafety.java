package com.travexa.trip.storage;

import java.nio.file.Path;
import java.util.Arrays;

public final class FileSafety {

    private FileSafety() {
    }

    public static boolean matchesSignature(String ext, byte[] head) {
        if (ext == null || head == null) {
            return false;
        }

        return switch (ext.toLowerCase()) {
            case "pdf" -> startsWith(head, new byte[]{'%', 'P', 'D', 'F'});
            case "png" -> startsWith(head, new byte[]{
                    (byte) 0x89, 'P', 'N', 'G'
            });
            case "jpg" -> startsWith(head, new byte[]{
                    (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
            });
            default -> false;
        };
    }

    public static Path resolveInside(Path root, String... parts) {
        Path normalizedRoot = root.toAbsolutePath().normalize();
        Path resolved = normalizedRoot;

        for (String part : parts) {
            resolved = resolved.resolve(part);
        }

        resolved = resolved.toAbsolutePath().normalize();

        if (!resolved.startsWith(normalizedRoot)) {
            throw new IllegalArgumentException("Path escapes storage root");
        }

        return resolved;
    }

    public static String displayName(String original) {
        if (original == null || original.isBlank()) {
            return "document";
        }

        String name = original.substring(
                Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1
        );

        name = name.replaceAll("[^A-Za-z0-9._ -]", "_");

        return name.length() > 120
                ? name.substring(name.length() - 120)
                : name;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length
                && Arrays.equals(Arrays.copyOf(data, prefix.length), prefix);
    }
}
