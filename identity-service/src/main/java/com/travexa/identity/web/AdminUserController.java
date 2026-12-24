package com.travexa.identity.web;

import com.travexa.identity.domain.User;
import com.travexa.identity.repo.UserRepository;
import com.travexa.identity.web.Dtos.StatusRequest;
import com.travexa.identity.web.Dtos.UserResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final UserRepository userRepository;

    public AdminUserController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping
    public Page<UserResponse> listUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);

        return userRepository.findAll(
                        PageRequest.of(
                                safePage,
                                safeSize,
                                Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(UserResponse::from);
    }

    @PatchMapping("/{id}/status")
    public UserResponse updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody StatusRequest request) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found: " + id));

        user.setEnabled(request.enabled());
        return UserResponse.from(userRepository.save(user));
    }
}
