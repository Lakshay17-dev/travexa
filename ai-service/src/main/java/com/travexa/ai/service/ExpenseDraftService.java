package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ExpenseDraftService {

    public record Parsed(
            String description,
            BigDecimal amount,
            String paidBy,
            List<String> participants
    ) {}

    public record Draft(
            String description,
            BigDecimal amount,
            UUID paidBy,
            List<UUID> participants,
            List<String> unresolvedNames,
            String splitType,
            String note
    ) {}

    private final ChatClient chatClient;
    private final PeerClient peerClient;
    private final NameResolver nameResolver;

    public ExpenseDraftService(
            ChatClient chatClient,
            PeerClient peerClient,
            NameResolver nameResolver
    ) {
        this.chatClient = chatClient;
        this.peerClient = peerClient;
        this.nameResolver = nameResolver;
    }

    public Draft parse(UUID tripId, String text, AuthUser user) {
        if (text == null || text.isBlank() || text.length() > 500) {
            throw ApiException.badRequest(
                    "Expense description must contain 1 to 500 characters");
        }

        PeerClient.Trip trip = peerClient.getTrip(tripId, user);
        List<PeerClient.Member> members =
                peerClient.getMembers(tripId, user);

        if (members == null || members.isEmpty()) {
            throw ApiException.badRequest("Trip has no members");
        }

        Parsed parsed;

        try {
            parsed = chatClient.prompt()
                    .user("""
                            Extract an expense draft from the following sentence.

                            Return:
                            - description
                            - amount as a numeric decimal
                            - paidBy as the person's name
                            - participants as a list of names

                            Do not invent missing names or amounts.
                            Use "me" when the sentence clearly identifies the
                            authenticated speaker as the payer or participant.
                            Use "everyone" only when all trip members are intended.

                            Trip: %s
                            Destination: %s
                            Sentence: %s
                            """.formatted(
                            trip.name(),
                            trip.destination(),
                            text))
                    .call()
                    .entity(Parsed.class);
        } catch (RuntimeException ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "AI could not extract the expense details. Please try again.");
        }

        if (parsed == null || parsed.description() == null
                || parsed.description().isBlank()
                || parsed.amount() == null
                || parsed.paidBy() == null
                || parsed.paidBy().isBlank()
                || parsed.participants() == null
                || parsed.participants().isEmpty()) {
            throw ApiException.badRequest(
                    "Could not extract valid expense details");
        }

        BigDecimal amount;

        try {
            amount = parsed.amount().setScale(2, RoundingMode.UNNECESSARY);
            amount.movePointRight(2).longValueExact();
        } catch (ArithmeticException ex) {
            throw ApiException.badRequest(
                    "Amount must have at most 2 decimal places and fit in range");
        }

        if (amount.signum() <= 0) {
            throw ApiException.badRequest("Expense amount must be positive");
        }

        var payer = nameResolver.resolve(
                parsed.paidBy(), members, user);

        LinkedHashSet<String> unresolved = new LinkedHashSet<>();
        UUID paidBy = null;

        if (payer.isPresent()) {
            paidBy = payer.get();
        } else {
            unresolved.add(parsed.paidBy().trim());
        }

        LinkedHashSet<UUID> participantIds = new LinkedHashSet<>();

        boolean everyone = parsed.participants().stream()
                .anyMatch(nameResolver::isEveryone);

        if (everyone) {
            members.forEach(member ->
                    participantIds.add(member.userId()));
        } else {
            for (String name : parsed.participants()) {
                var resolved = nameResolver.resolve(name, members, user);

                if (resolved.isPresent()) {
                    participantIds.add(resolved.get());
                } else if (name != null && !name.isBlank()) {
                    unresolved.add(name.trim());
                }
            }
        }

        String note = unresolved.isEmpty() && !participantIds.isEmpty()
                && paidBy != null
                ? "Draft only. Review it before creating an expense."
                : "Incomplete draft. Resolve the listed names and confirm the payer and participants before creating the expense.";

        return new Draft(
                parsed.description().trim(),
                amount,
                paidBy,
                List.copyOf(participantIds),
                List.copyOf(unresolved),
                "EQUAL",
                note
        );
    }
}
