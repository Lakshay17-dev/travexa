package com.travexa.trip.service;

import com.travexa.common.security.AuthUser;
import com.travexa.common.web.ApiException;
import com.travexa.trip.domain.TripDocument;
import com.travexa.trip.domain.TripRole;
import com.travexa.trip.repository.TripDocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private TripDocumentRepository documents;

    @Mock
    private TripAccessService access;

    @TempDir
    Path storageDir;

    private DocumentService service;

    private final UUID userId = UUID.randomUUID();
    private final UUID tripId = UUID.randomUUID();

    private final AuthUser user = new AuthUser(
            userId,
            "traveller@example.com",
            "Test Traveller",
            List.of("USER"),
            "test-token"
    );

    @BeforeEach
    void setUp() {
        service = new DocumentService(documents, access, storageDir.toString());
    }

    @Test
    void uploadStoresValidPdfWithGeneratedFilename() throws Exception {
        byte[] content = {
                '%', 'P', 'D', 'F', '-', '1', '.', '7',
                '\n', 't', 'e', 's', 't'
        };

        MockMultipartFile file = new MockMultipartFile(
                "file", "ticket.pdf", "application/pdf", content
        );

        when(documents.save(any(TripDocument.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.upload(user, tripId, file);

        assertThat(response.tripId()).isEqualTo(tripId);
        assertThat(response.originalName()).isEqualTo("ticket.pdf");
        assertThat(response.contentType()).isEqualTo("application/pdf");
        assertThat(response.sizeBytes()).isEqualTo((long) content.length);

        verify(access).requireRole(tripId, userId, TripRole.EDITOR);
        verify(documents).save(any(TripDocument.class));

        Path tripDirectory = storageDir.resolve(tripId.toString());

        try (var storedFiles = Files.list(tripDirectory)) {
            List<Path> paths = storedFiles.toList();

            assertThat(paths).hasSize(1);
            assertThat(paths.get(0).getFileName().toString())
                    .matches("[0-9a-fA-F-]{36}\\.pdf");
            assertThat(Files.readAllBytes(paths.get(0))).containsExactly(content);
        }
    }

    @Test
    void uploadRejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "empty.pdf", "application/pdf", new byte[0]
        );

        assertThatThrownBy(() -> service.upload(user, tripId, file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("non-empty");

        verify(documents, never()).save(any());
    }

    @Test
    void uploadRejectsFileLargerThanFiveMb() {
        byte[] content = new byte[5 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file", "large.pdf", "application/pdf", content
        );

        assertThatThrownBy(() -> service.upload(user, tripId, file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("5 MB");

        verify(documents, never()).save(any());
    }

    @Test
    void uploadRejectsUnsupportedContentType() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "script.exe", "application/octet-stream",
                new byte[]{'M', 'Z', 0, 0}
        );

        assertThatThrownBy(() -> service.upload(user, tripId, file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Unsupported");

        verify(documents, never()).save(any());
    }

    @Test
    void uploadRejectsInvalidPdfSignature() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "application/pdf",
                "This is not a PDF".getBytes()
        );

        assertThatThrownBy(() -> service.upload(user, tripId, file))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("does not match");

        verify(documents, never()).save(any());
    }

    @Test
    void listRequiresViewerRoleAndReturnsDocuments() {
        when(documents.findByTripIdOrderByUploadedAtDesc(tripId))
                .thenReturn(List.of());

        var result = service.list(user, tripId);

        assertThat(result).isEmpty();
        verify(access).requireRole(tripId, userId, TripRole.VIEWER);
    }

    @Test
    void downloadReturnsStoredFileForAuthorizedViewer() throws Exception {
        String storedName = UUID.randomUUID() + ".pdf";

        TripDocument document = new TripDocument(
                tripId, "ticket.pdf", storedName,
                "application/pdf", 8L, userId
        );

        Path tripDirectory = storageDir.resolve(tripId.toString());
        Files.createDirectories(tripDirectory);

        Path storedFile = tripDirectory.resolve(storedName);
        Files.write(storedFile, new byte[]{
                '%', 'P', 'D', 'F', '-', '1', '.', '7'
        });

        when(documents.findByIdAndTripId(document.getId(), tripId))
                .thenReturn(Optional.of(document));

        DocumentService.Download result =
                service.download(user, tripId, document.getId());

        assertThat(result.document()).isSameAs(document);
        assertThat(result.path()).isEqualTo(storedFile);
        verify(access).requireRole(tripId, userId, TripRole.VIEWER);
    }

    @Test
    void downloadRejectsMissingDocument() {
        UUID documentId = UUID.randomUUID();

        when(documents.findByIdAndTripId(documentId, tripId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.download(user, tripId, documentId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Document not found");
    }

    @Test
    void downloadRejectsMissingPhysicalFile() {
        String storedName = UUID.randomUUID() + ".pdf";

        TripDocument document = new TripDocument(
                tripId, "ticket.pdf", storedName,
                "application/pdf", 8L, userId
        );

        when(documents.findByIdAndTripId(document.getId(), tripId))
                .thenReturn(Optional.of(document));

        assertThatThrownBy(() ->
                service.download(user, tripId, document.getId()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Document file not found");
    }

    @Test
    void deleteRemovesDatabaseRecordAndPhysicalFile() throws Exception {
        String storedName = UUID.randomUUID() + ".pdf";

        TripDocument document = new TripDocument(
                tripId, "ticket.pdf", storedName,
                "application/pdf", 8L, userId
        );

        Path tripDirectory = storageDir.resolve(tripId.toString());
        Files.createDirectories(tripDirectory);

        Path storedFile = tripDirectory.resolve(storedName);
        Files.write(storedFile, new byte[]{
                '%', 'P', 'D', 'F', '-', '1', '.', '7'
        });

        when(documents.findByIdAndTripId(document.getId(), tripId))
                .thenReturn(Optional.of(document));

        service.delete(user, tripId, document.getId());

        verify(access).requireRole(tripId, userId, TripRole.EDITOR);
        verify(documents).delete(document);
        assertThat(Files.exists(storedFile)).isFalse();
    }

    @Test
    void deleteRejectsMissingDocument() {
        UUID documentId = UUID.randomUUID();

        when(documents.findByIdAndTripId(documentId, tripId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(user, tripId, documentId))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Document not found");

        verify(documents, never()).delete(any());
    }
}