package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SummaryService {

    private final ChatClient chatClient;
    private final PeerClient peerClient;

    public SummaryService(ChatClient chatClient, PeerClient peerClient) {
        this.chatClient = chatClient;
        this.peerClient = peerClient;
    }

    public String summarize(UUID tripId, AuthUser user) {
        PeerClient.Trip trip = peerClient.getTrip(tripId, user);

        List<PeerClient.Activity> activities =
                peerClient.getActivities(tripId, user);

        List<PeerClient.Balance> balances =
                peerClient.getBalances(tripId, user);

        List<PeerClient.Transfer> transfers =
                peerClient.getSettlementSuggestions(tripId, user);

        String narrative;

        try {
            narrative = chatClient.prompt()
                    .user("""
                            Create a concise descriptive trip summary
                            in at most 4 sentences.

                            Use only the supplied trip and activity facts.
                            Do not calculate, estimate or invent information.
                            Do not include financial figures, balances,
                            payments or settlement suggestions.

                            Trip:
                            Name: %s
                            Destination: %s
                            Start: %s
                            End: %s
                            Status: %s

                            Activities:
                            %s

                            If there are no activities, mention that
                            no activities are planned.
                            """.formatted(
                            trip.name(),
                            trip.destination(),
                            trip.startDate(),
                            trip.endDate(),
                            trip.status(),
                            activities))
                    .call()
                    .content();
        } catch (RuntimeException ex) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "AI could not generate the trip summary. Please try again.");
        }

        if (narrative == null || narrative.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "AI returned an empty trip summary. Please try again.");
        }

        StringBuilder summary = new StringBuilder(narrative.trim());

        summary.append("\n\nCurrent balances:\n");

        if (balances == null || balances.isEmpty()) {
            summary.append("No balance data available.");
        } else {
            balances.forEach(balance -> summary
                    .append("- ")
                    .append(balance.name())
                    .append(": ")
                    .append(balance.balance().setScale(
                            2, RoundingMode.UNNECESSARY).toPlainString())
                    .append("\n"));
        }

        summary.append("\nSettlement suggestions:\n");

        if (transfers == null || transfers.isEmpty()) {
            summary.append("No settlement suggestions available.");
        } else {
            transfers.forEach(transfer -> summary
                    .append("- ")
                    .append(transfer.fromName())
                    .append(" pays ")
                    .append(transfer.toName())
                    .append(": ")
                    .append(transfer.amount().setScale(
                            2, RoundingMode.UNNECESSARY).toPlainString())
                    .append("\n"));
        }

        return summary.toString().trim();
    }
}