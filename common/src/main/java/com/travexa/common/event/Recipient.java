package com.travexa.common.event;

import java.util.UUID;

public record Recipient(
        UUID userId,
        String email,
        String name
) {
}
