package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class NameResolver {

    public Optional<UUID> resolve(
            String suppliedName,
            List<PeerClient.Member> members,
            AuthUser currentUser
    ) {
        if (suppliedName == null || suppliedName.isBlank()) {
            return Optional.empty();
        }

        String name = suppliedName.trim();

        if (List.of("me", "i", "myself").contains(
                name.toLowerCase(Locale.ROOT))) {
            return Optional.of(currentUser.id());
        }

        List<PeerClient.Member> exactMatches = members.stream()
                .filter(member -> member.fullName() != null)
                .filter(member -> member.fullName().equalsIgnoreCase(name))
                .toList();

        if (exactMatches.size() == 1) {
            return Optional.of(exactMatches.getFirst().userId());
        }

        if (exactMatches.size() > 1) {
            return Optional.empty();
        }

        List<PeerClient.Member> firstNameMatches = members.stream()
                .filter(member -> member.fullName() != null)
                .filter(member -> firstName(member.fullName())
                        .equalsIgnoreCase(name))
                .toList();

        if (firstNameMatches.size() == 1) {
            return Optional.of(firstNameMatches.getFirst().userId());
        }

        return Optional.empty();
    }

    public List<UUID> resolveParticipants(
            List<String> suppliedNames,
            List<PeerClient.Member> members,
            AuthUser currentUser
    ) {
        if (suppliedNames == null || suppliedNames.isEmpty()) {
            return List.of();
        }

        List<UUID> resolved = new ArrayList<>();

        for (String name : suppliedNames) {
            Optional<UUID> userId = resolve(name, members, currentUser);

            if (userId.isPresent() && !resolved.contains(userId.get())) {
                resolved.add(userId.get());
            }
        }

        return List.copyOf(resolved);
    }

    public boolean isEveryone(String value) {
        if (value == null) {
            return false;
        }

        return List.of(
                "everyone",
                "everybody",
                "all",
                "all of us",
                "us"
        ).contains(value.trim().toLowerCase(Locale.ROOT));
    }

    private String firstName(String fullName) {
        String normalized = fullName.trim();
        int separator = normalized.indexOf(' ');

        return separator < 0
                ? normalized
                : normalized.substring(0, separator);
    }
}