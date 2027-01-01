package com.travexa.ai.client;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PeerClient {

    public record Trip(
            UUID id,
            String name,
            String destination,
            LocalDate startDate,
            LocalDate endDate,
            String status
    ) {}

    public record Member(
            UUID userId,
            String email,
            String fullName,
            String role
    ) {}

    public record Activity(
            UUID id,
            UUID tripId,
            String title,
            String description,
            String location,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            UUID createdBy
    ) {}

    public record Balance(
            UUID userId,
            String name,
            BigDecimal balance
    ) {}

    public record Transfer(
            UUID fromUser,
            String fromName,
            UUID toUser,
            String toName,
            BigDecimal amount
    ) {}

    private final RestClient tripClient;
    private final RestClient expenseClient;

    public PeerClient(
            RestClient.Builder builder,
            @Value("${travexa.services.trip-url}") String tripUrl,
            @Value("${travexa.services.expense-url}") String expenseUrl
    ) {
        this.tripClient = builder.clone().baseUrl(tripUrl).build();
        this.expenseClient = builder.clone().baseUrl(expenseUrl).build();
    }

    public Trip getTrip(UUID tripId, AuthUser user) {
        return tripGet("/api/v1/trips/{tripId}", tripId, user, Trip.class);
    }

    public List<Member> getMembers(UUID tripId, AuthUser user) {
        return tripGet(
                "/api/v1/trips/{tripId}/members",
                tripId,
                user,
                new ParameterizedTypeReference<List<Member>>() {}
        );
    }

    public List<Activity> getActivities(UUID tripId, AuthUser user) {
        return tripGet(
                "/api/v1/trips/{tripId}/activities",
                tripId,
                user,
                new ParameterizedTypeReference<List<Activity>>() {}
        );
    }

    public List<Balance> getBalances(UUID tripId, AuthUser user) {
        return expenseGet(
                "/api/v1/trips/{tripId}/balances",
                tripId,
                user,
                new ParameterizedTypeReference<List<Balance>>() {}
        );
    }

    public List<Transfer> getSettlementSuggestions(UUID tripId, AuthUser user) {
        return expenseGet(
                "/api/v1/trips/{tripId}/settlement-suggestions",
                tripId,
                user,
                new ParameterizedTypeReference<List<Transfer>>() {}
        );
    }

    private <T> T tripGet(
            String path,
            UUID tripId,
            AuthUser user,
            Class<T> responseType
    ) {
        try {
            return tripClient.get()
                    .uri(path, tripId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                    .retrieve()
                    .body(responseType);
        } catch (RestClientResponseException ex) {
            throw mapResponseError(ex, "Trip");
        } catch (RestClientException ex) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Trip Service is temporarily unavailable"
            );
        }
    }

    private <T> T tripGet(
            String path,
            UUID tripId,
            AuthUser user,
            ParameterizedTypeReference<T> responseType
    ) {
        try {
            return tripClient.get()
                    .uri(path, tripId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                    .retrieve()
                    .body(responseType);
        } catch (RestClientResponseException ex) {
            throw mapResponseError(ex, "Trip");
        } catch (RestClientException ex) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Trip Service is temporarily unavailable"
            );
        }
    }

    private <T> T expenseGet(
            String path,
            UUID tripId,
            AuthUser user,
            ParameterizedTypeReference<T> responseType
    ) {
        try {
            return expenseClient.get()
                    .uri(path, tripId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token())
                    .retrieve()
                    .body(responseType);
        } catch (RestClientResponseException ex) {
            throw mapResponseError(ex, "Expense");
        } catch (RestClientException ex) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Expense Service is temporarily unavailable"
            );
        }
    }

    private ApiException mapResponseError(
            RestClientResponseException ex,
            String service
    ) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());

        if (status == HttpStatus.NOT_FOUND || status == HttpStatus.FORBIDDEN) {
            return ApiException.notFound("Trip not found");
        }

        if (status == HttpStatus.UNAUTHORIZED) {
            return ApiException.unauthorized(
                    "Authentication with " + service + " Service failed"
            );
        }

        return new ApiException(
                HttpStatus.BAD_GATEWAY,
                service + " Service request failed"
        );
    }
}