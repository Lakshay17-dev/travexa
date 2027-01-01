package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

@Service
public class SummaryService {

    private final ChatClient chatClient;
    private final PeerClient peerClient;

    public SummaryService(
            ChatClient chatClient,
            PeerClient peerClient
    ) {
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

        String result = chatClient.prompt()
                .user("""
                        Create a concise trip summary in at most 6 sentences.

                        Use only the facts provided below.

                        Trip:
                        Name: %s
                        Destination: %s
                        Start: %s
                        End: %s
                        Status: %s

                        Activities:
                        %s

                        Current balances:
                        %s

                        Settlement suggestions:
                        %s

                        Rules:
                        - Never calculate or modify any amount.
                        - Copy all financial figures exactly.
                        - Do not invent missing activities or names.
                        - Clearly distinguish current balances from
                          suggested settlements.
                        - If a section is empty, say there is no data.
                        - Do not claim that suggested settlements
                          have already been paid.
                        """.formatted(
                        trip.name(),
                        trip.destination(),
                        trip.startDate(),
                        trip.endDate(),
                        trip.status(),
                        activities,
                        balances,
                        transfers))
                .call()
                .content();

        if (result == null || result.isBlank()) {
            throw ApiException.badRequest(
                    "Could not generate trip summary");
        }

        return result.trim();
    }
}