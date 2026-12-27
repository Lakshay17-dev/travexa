package com.travexa.expense.client;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class TripClient {

    public enum Role {
        VIEWER,
        EDITOR,
        OWNER;

        public boolean atLeast(Role minimum) {
            return ordinal() >= minimum.ordinal();
        }
    }

    public record Member(
            UUID userId,
            String email,
            String fullName,
            Role role) {
    }

    public record TripInfo(
            UUID id,
            String name,
            String status) {
    }

    public record Context(
            TripInfo trip,
            Map<UUID, Member> members,
            Member me) {

        public void requireRole(Role minimum) {
            if (!me.role().atLeast(minimum)) {
                throw ApiException.forbidden(
                        "This action requires the " + minimum + " role");
            }
        }

        public Member member(UUID id) {
            Member member = members.get(id);

            if (member == null) {
                throw ApiException.badRequest(
                        "User " + id + " is not a member of this trip");
            }

            return member;
        }
    }

    private final RestClient http;

    public TripClient(
            RestClient.Builder builder,
            @Value("${travexa.trip-service.url}") String baseUrl) {

        this.http = builder.baseUrl(baseUrl).build();
    }

    public Context context(UUID tripId, AuthUser user) {
        try {
            String authorization = "Bearer " + user.token();

            TripInfo trip = http.get()
                    .uri("/api/v1/trips/{id}", tripId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(TripInfo.class);

            List<Member> memberList = http.get()
                    .uri("/api/v1/trips/{id}/members", tripId)
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .body(new org.springframework.core.ParameterizedTypeReference<
                            List<Member>>() {});

            if (trip == null || memberList == null) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, 
                        "Trip Service returned an empty response");
            }

            Map<UUID, Member> members = memberList.stream()
                    .collect(Collectors.toMap(
                            Member::userId,
                            Function.identity()));

            Member me = members.get(user.id());

            if (me == null) {
                throw ApiException.notFound("Trip not found");
            }

            return new Context(trip, members, me);

        } catch (RestClientResponseException ex) {
            HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());

            if (status == HttpStatus.NOT_FOUND ||
                    status == HttpStatus.FORBIDDEN) {
                throw ApiException.notFound("Trip not found");
            }

            if (status == HttpStatus.UNAUTHORIZED) {
                throw ApiException.unauthorized(
                        "Authentication with Trip Service failed");
            }

            throw new ApiException(HttpStatus.BAD_GATEWAY, 
                    "Trip Service request failed");

        } catch (RestClientException ex) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, 
                    "Trip Service is temporarily unavailable");
        }
    }
}