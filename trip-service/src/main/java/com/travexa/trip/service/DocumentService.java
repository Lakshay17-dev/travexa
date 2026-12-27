package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.TripDocument;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.TripDocumentRepository;
import com.travexa.trip.storage.FileSafety;
import com.travexa.trip.web.TripDtos.DocumentResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class DocumentService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "application/pdf", "pdf",
            "image/png", "png",
            "image/jpeg", "jpg"
    );

    private final TripDocumentRepository documents;
    private final TripAccessService access;
    private final Path storageRoot;

    public DocumentService(
            TripDocumentRepository documents,
            TripAccessService access,
            @Value("${travexa.storage.dir}") String storageDir
    ) {
        this.documents = documents;
        this.access = access;
        this.storageRoot = Path.of(storageDir).toAbsolutePath().normalize();

        try {
            Files.createDirectories(this.storageRoot);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not initialize document storage", exception);
        }
    }

    @Transactional
    public DocumentResponse upload(AuthUser user, UUID tripId, MultipartFile file)
            throws IOException {

        access.requireRole(tripId, user.id(), TripRole.EDITOR);

        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A non-empty file is required");
        }

        if (file.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "File must not exceed 5 MB");
        }

        String contentType = file.getContentType() == null
                ? ""
                : file.getContentType().trim().toLowerCase(Locale.ROOT);

        String extension = ALLOWED_TYPES.get(contentType);

        if (extension == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Unsupported file type");
        }

        byte[] header;
        try (InputStream input = file.getInputStream()) {
            header = input.readNBytes(8);
        }

        if (!FileSafety.matchesSignature(extension, header)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "File content does not match its type");
        }

        String storedName = UUID.randomUUID() + "." + extension;
        Path target = FileSafety.resolveInside(
                storageRoot,
                tripId.toString(),
                storedName
        );

        Files.createDirectories(target.getParent());

        try (InputStream input = file.getInputStream()) {
            Files.copy(input, target);
        }

        try {
            TripDocument document = new TripDocument(
                    tripId,
                    FileSafety.displayName(file.getOriginalFilename()),
                    storedName,
                    contentType,
                    file.getSize(),
                    user.id()
            );

            return DocumentResponse.of(documents.save(document));
        } catch (RuntimeException exception) {
            Files.deleteIfExists(target);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public java.util.List<DocumentResponse> list(AuthUser user, UUID tripId) {
        access.requireRole(tripId, user.id(), TripRole.VIEWER);

        return documents.findByTripIdOrderByUploadedAtDesc(tripId)
                .stream()
                .map(DocumentResponse::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public Download download(AuthUser user, UUID tripId, UUID documentId)
            throws IOException {

        access.requireRole(tripId, user.id(), TripRole.VIEWER);

        TripDocument document = documents.findByIdAndTripId(documentId, tripId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Document not found"
                ));

        Path path = FileSafety.resolveInside(
                storageRoot,
                tripId.toString(),
                document.getStoredName()
        );

        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Document file not found");
        }

        return new Download(document, path);
    }

    @Transactional
    public void delete(AuthUser user, UUID tripId, UUID documentId)
            throws IOException {

        access.requireRole(tripId, user.id(), TripRole.EDITOR);

        TripDocument document = documents.findByIdAndTripId(documentId, tripId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Document not found"
                ));

        Path path = FileSafety.resolveInside(
                storageRoot,
                tripId.toString(),
                document.getStoredName()
        );

        documents.delete(document);
        Files.deleteIfExists(path);
    }

    public record Download(TripDocument document, Path path) {
    }
}
