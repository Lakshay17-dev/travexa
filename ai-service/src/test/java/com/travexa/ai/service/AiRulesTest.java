package com.travexa.ai.service;

import com.travexa.ai.client.PeerClient;
import com.travexa.common.security.AuthUser;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AiRulesTest {

    private final NameResolver resolver = new NameResolver();

    private final UUID currentId =
            UUID.fromString("10000000-0000-0000-0000-000000000001");

    private final UUID riyaId =
            UUID.fromString("10000000-0000-0000-0000-000000000002");

    private final UUID karanId =
            UUID.fromString("10000000-0000-0000-0000-000000000003");

    private final AuthUser currentUser = new AuthUser(
            currentId, "me@example.com", "Aman", List.of("USER"), "test-token");

    private final List<PeerClient.Member> members = List.of(
            new PeerClient.Member(currentId, "me@example.com", "Aman Sharma", "OWNER"),
            new PeerClient.Member(riyaId, "riya@example.com", "Riya Verma", "EDITOR"),
            new PeerClient.Member(karanId, "karan@example.com", "Karan Singh", "VIEWER")
    );

    @Test
    void resolvesCurrentUserAliases() {
        assertEquals(currentId, resolver.resolve("me", members, currentUser).orElseThrow());
        assertEquals(currentId, resolver.resolve("myself", members, currentUser).orElseThrow());
        assertEquals(currentId, resolver.resolve("I", members, currentUser).orElseThrow());
    }

    @Test
    void resolvesExactAndUniqueFirstNames() {
        assertEquals(riyaId, resolver.resolve("Riya Verma", members, currentUser).orElseThrow());
        assertEquals(karanId, resolver.resolve("Karan", members, currentUser).orElseThrow());
    }

    @Test
    void doesNotGuessUnknownOrAmbiguousNames() {
        List<PeerClient.Member> ambiguousMembers = List.of(
                new PeerClient.Member(riyaId, "riya1@example.com", "Riya Verma", "EDITOR"),
                new PeerClient.Member(karanId, "riya2@example.com", "Riya Sharma", "VIEWER")
        );

        assertTrue(resolver.resolve("Riya", ambiguousMembers, currentUser).isEmpty());
        assertTrue(resolver.resolve("Unknown Person", members, currentUser).isEmpty());
    }

    @Test
    void recognizesEveryoneAliases() {
        assertTrue(resolver.isEveryone("everyone"));
        assertTrue(resolver.isEveryone("ALL"));
        assertTrue(resolver.isEveryone("all of us"));
        assertFalse(resolver.isEveryone("Riya"));
    }

    @Test
    void filtersItineraryDatesAndInvalidTitles() {
        ItineraryService service = new ItineraryService(null, null);

        List<ItineraryService.RawSuggestion> raw = List.of(
                new ItineraryService.RawSuggestion(
                        "Beach visit", "Relax at the beach", "Goa",
                        LocalDate.parse("2027-01-02"),
                        LocalTime.of(9, 0), LocalTime.of(11, 0)),
                new ItineraryService.RawSuggestion(
                        "Outside trip", "Invalid date", "Goa",
                        LocalDate.parse("2027-01-05"),
                        null, null),
                new ItineraryService.RawSuggestion(
                        " ", "Blank title", "Goa",
                        LocalDate.parse("2027-01-03"),
                        null, null),
                new ItineraryService.RawSuggestion(
                        "Missing date", "No date", "Goa",
                        null, null, null)
        );

        List<ItineraryService.Suggestion> result =
                service.validateSuggestions(
                        raw,
                        LocalDate.parse("2027-01-01"),
                        LocalDate.parse("2027-01-03"));

        assertEquals(1, result.size());
        assertEquals("Beach visit", result.getFirst().title());
    }

    @Test
    void invalidTimeRangeIsRemovedButSuggestionIsKept() {
        ItineraryService service = new ItineraryService(null, null);

        var raw = new ItineraryService.RawSuggestion(
                "Visit museum", "Museum visit", "Goa",
                LocalDate.parse("2027-01-02"),
                LocalTime.of(15, 0), LocalTime.of(10, 0));

        var result = service.validateSuggestions(
                List.of(raw),
                LocalDate.parse("2027-01-01"),
                LocalDate.parse("2027-01-03"));

        assertEquals(1, result.size());
        assertNull(result.getFirst().startTime());
        assertNull(result.getFirst().endTime());
    }

    @Test
    void sanitizesMissingDescriptionAndLocation() {
        ItineraryService service = new ItineraryService(null, null);

        var raw = new ItineraryService.RawSuggestion(
                "  Beach visit  ", null, null,
                LocalDate.parse("2027-01-02"),
                LocalTime.of(9, 0), LocalTime.of(11, 0));

        var result = service.validateSuggestions(
                List.of(raw),
                LocalDate.parse("2027-01-01"),
                LocalDate.parse("2027-01-03"));

        assertEquals(1, result.size());
        assertEquals("Beach visit", result.getFirst().title());
        assertEquals("", result.getFirst().description());
        assertEquals("", result.getFirst().location());
    }
}