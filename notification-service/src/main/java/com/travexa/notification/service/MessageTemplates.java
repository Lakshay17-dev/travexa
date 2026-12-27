package com.travexa.notification.service;

import com.travexa.common.event.DomainEvent;
import java.util.Map;

public final class MessageTemplates {

    public record Message(String subject, String body) {
    }

    private MessageTemplates() {
    }

    public static Message render(DomainEvent event) {
        Map<String, String> data =
                event.data() == null ? Map.of() : event.data();

        String trip = event.tripName() == null
                ? "your trip"
                : event.tripName();

        return switch (event.type()) {
            case "INVITATION_CREATED" -> new Message(
                    data.getOrDefault("invitedBy", "Someone")
                            + " invited you to \"" + trip + "\" on Travexa",
                    """
                    Hello,

                    %s invited you to join the trip "%s" as %s.

                    To accept, sign in to Travexa and submit this invitation
                    token to POST /api/v1/invitations/accept:

                    %s

                    The invitation expires in %s days.
                    """.formatted(
                            data.getOrDefault("invitedBy", "Someone"),
                            trip,
                            data.getOrDefault("role", "VIEWER"),
                            data.getOrDefault("inviteToken", ""),
                            data.getOrDefault("expiresInDays", "7"))
            );

            case "MEMBER_JOINED" -> new Message(
                    data.getOrDefault("memberName", "A member")
                            + " joined \"" + trip + "\"",
                    data.getOrDefault("memberName", "A member")
                            + " accepted the invitation and is now a "
                            + data.getOrDefault("role", "member")
                            + " of " + trip + "."
            );

            case "TRIP_STATUS_CHANGED" -> new Message(
                    "\"" + trip + "\" is now "
                            + data.getOrDefault("status", "updated"),
                    data.getOrDefault("changedBy", "Someone")
                            + " changed the status of " + trip + " to "
                            + data.getOrDefault("status", "updated") + "."
            );

            case "EXPENSE_CREATED" -> new Message(
                    "New expense in \"" + trip + "\"",
                    data.getOrDefault("paidByName", "Someone")
                            + " paid INR "
                            + data.getOrDefault("amount", "unknown")
                            + " for \""
                            + data.getOrDefault("description", "an expense")
                            + "\". Your share: INR "
                            + data.getOrDefault("yourShare", "see app") + "."
            );

            case "SETTLEMENT_RECORDED" -> new Message(
                    "Payment recorded in \"" + trip + "\"",
                    data.getOrDefault("fromName", "Someone")
                            + " paid "
                            + data.getOrDefault("toName", "another member")
                            + " INR "
                            + data.getOrDefault("amount", "unknown") + "."
            );

            default -> new Message(
                    "Update on \"" + trip + "\"",
                    "Something changed in " + trip + "."
            );
        };
    }
}