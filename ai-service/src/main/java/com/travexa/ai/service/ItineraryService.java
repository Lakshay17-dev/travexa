
package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;

@Service
public class ItineraryService {

        public record RawSuggestion(
                        String title,
                        String description,
                        String location,
                        LocalDate date,
                        LocalTime startTime,
                        LocalTime endTime) {
        }

        public record Suggestion(
                        String title,
                        String description,
                        String location,
                        LocalDate date,
                        LocalTime startTime,
                        LocalTime endTime) {
        }

        private final ChatClient chatClient;
        private final PeerClient peerClient;

        public ItineraryService(ChatClient chatClient, PeerClient peerClient) {
                this.chatClient = chatClient;
                this.peerClient = peerClient;
        }

        public List<Suggestion> suggest(
                        UUID tripId,
                        String preferences,
                        AuthUser user) {
                if (preferences != null && preferences.length() > 500) {
                        throw ApiException.badRequest(
                                        "Preferences cannot exceed 500 characters");
                }

                PeerClient.Trip trip = peerClient.getTrip(tripId, user);

                if (trip.startDate() == null || trip.endDate() == null
                                || trip.endDate().isBefore(trip.startDate())) {
                        throw ApiException.badRequest("Trip dates are invalid");
                }

                long days = ChronoUnit.DAYS.between(
                                trip.startDate(), trip.endDate()) + 1;

                if (days > 14) {
                        throw ApiException.badRequest(
                                        "AI itinerary suggestions support trips up to 14 days");
                }

                String preferenceText = preferences == null || preferences.isBlank()
                                ? "General sightseeing, local food and a balanced pace"
                                : preferences.trim();

                List<RawSuggestion> result = chatClient.prompt()
                                .system("""
                                                You are a travel itinerary planner.

                                                Return ONLY a valid JSON array. Do not wrap it
                                                in an object or add markdown fences.

                                                Each array element must contain:
                                                title, description, location, date,
                                                startTime and endTime.

                                                Use ISO dates (yyyy-MM-dd) and 24-hour times
                                                (HH:mm). Times may be null.

                                                Suggest 2 or 3 activities for each trip day.
                                                Every date must be within the supplied trip dates.
                                                """)
                                .user("""
                                                Trip: %s
                                                Destination: %s
                                                Start date: %s
                                                End date: %s
                                                Preferences: %s

                                                Return suggestions only. Do not save anything.
                                                """.formatted(
                                                trip.name(),
                                                trip.destination(),
                                                trip.startDate(),
                                                trip.endDate(),
                                                preferenceText))
                                .call()
                                .entity(new ParameterizedTypeReference<List<RawSuggestion>>() {
                                });

                if (result == null) {
                        throw ApiException.badRequest(
                                        "Could not generate itinerary suggestions");
                }

                return validateSuggestions(
                                result, trip.startDate(), trip.endDate());
        }

        List<Suggestion> validateSuggestions(
                        List<RawSuggestion> suggestions,
                        LocalDate tripStart,
                        LocalDate tripEnd) {
                if (suggestions == null) {
                        return List.of();
                }

                return suggestions.stream()
                                .filter(raw -> raw != null
                                                && raw.title() != null
                                                && !raw.title().isBlank()
                                                && raw.date() != null
                                                && !raw.date().isBefore(tripStart)
                                                && !raw.date().isAfter(tripEnd))
                                .map(this::sanitize)
                                .toList();
        }

        private Suggestion sanitize(RawSuggestion raw) {
                LocalTime start = raw.startTime();
                LocalTime end = raw.endTime();

                if (start != null && end != null && !end.isAfter(start)) {
                        start = null;
                        end = null;
                }

                return new Suggestion(
                                raw.title().trim(),
                                raw.description(),
                                raw.location(),
                                raw.date(),
                                start,
                                end);
        }
}
