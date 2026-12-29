package org.example.e2eencryptedmediaserv.server.service;

import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import org.example.e2eencryptedmediaserv.server.model.BackupFile;
import org.example.e2eencryptedmediaserv.server.model.BlobMetadata;
import org.example.e2eencryptedmediaserv.server.model.Snapshot;
import org.example.e2eencryptedmediaserv.server.model.dto.BlobResponse;
import org.example.e2eencryptedmediaserv.server.model.dto.BlobUploadMetadata;
import org.example.e2eencryptedmediaserv.server.model.dto.SnapshotCreateRequest;
import org.example.e2eencryptedmediaserv.server.model.dto.SnapshotFileRequest;
import org.example.e2eencryptedmediaserv.server.repository.BackupFileRepository;
import org.example.e2eencryptedmediaserv.server.repository.BlobMetadataRepository;
import org.example.e2eencryptedmediaserv.server.repository.SnapshotRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BlobService {
    private final BlobMetadataRepository blobRepository;
    private final BlobStorage storage;
    private final SnapshotRepository snapshotRepository;
    private final BackupFileRepository backupFileRepository;
    private final int maxSnapshotFiles;
    private final long maxSnapshotSizeBytes;
    private final int orphanRetentionHours;

    public BlobService(BlobMetadataRepository blobRepository, BlobStorage storage, SnapshotRepository snapshotRepository,
                       BackupFileRepository backupFileRepository,
                       @Value("${app.storage.max-snapshot-files}") int maxSnapshotFiles,
                       @Value("${app.storage.max-snapshot-size-bytes}") long maxSnapshotSizeBytes,
                       @Value("${app.storage.orphan-retention-hours}") int orphanRetentionHours) {
        this.blobRepository = blobRepository;
        this.storage = storage;
        this.snapshotRepository = snapshotRepository;
        this.backupFileRepository = backupFileRepository;
        this.maxSnapshotFiles = maxSnapshotFiles;
        this.maxSnapshotSizeBytes = maxSnapshotSizeBytes;
        this.orphanRetentionHours = orphanRetentionHours;
    }

    @Transactional
    public BlobMetadata handleUpload(InputStream stream, BlobUploadMetadata meta, Long userId) {

        UUID id = UUID.randomUUID();

        String storageKey = storage.put(id, stream, userId);

        BlobMetadata blob = new BlobMetadata();
        blob.setId(id);
        blob.setHash(meta.cipherHash());
        blob.setStorageKey(storageKey);
        blob.setSize(meta.size());
        blob.setCreatedAt(Instant.now());
        blob.setMetadata(meta);
        blob.setUserId(userId);

        return blobRepository.save(blob);
    }

    @Transactional
    public Snapshot createSnapshot(SnapshotCreateRequest request, Long userId) {
        if (request.files() == null || request.files().isEmpty()) {
            throw new IllegalArgumentException("Snapshot must contain at least one file");
        }
        if (request.files().size() > maxSnapshotFiles) {
            throw new IllegalArgumentException("Snapshot contains too many files");
        }

        long requestedTotalSize;
        try {
            requestedTotalSize = request.files().stream()
                    .map(SnapshotFileRequest::size)
                    .filter(Objects::nonNull)
                    .reduce(0L, Math::addExact);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Snapshot size is invalid");
        }
        if (requestedTotalSize > maxSnapshotSizeBytes) {
            throw new IllegalArgumentException("Snapshot is larger than the configured limit");
        }

        // unique blobId
        Set<UUID> requestBlobIds = request.files().stream()
                .map(f -> UUID.fromString(f.blobId()))
                .collect(Collectors.toSet());

        // download blobs
        List<BlobMetadata> foundBlobs = blobRepository.findAllById(requestBlobIds);

        if (foundBlobs.size() != requestBlobIds.size()) {
            throw new IllegalArgumentException("Some blob IDs do not exist");
        }

        // check owner
        Map<UUID, BlobMetadata> blobMap = foundBlobs.stream()
                .collect(Collectors.toMap(BlobMetadata::getId, b -> b));

        Set<String> snapshotPaths = new HashSet<>();
        for (SnapshotFileRequest fileReq : request.files()) {
            UUID blobUuid = UUID.fromString(fileReq.blobId());
            BlobMetadata realBlob = blobMap.get(blobUuid);

            if (!realBlob.getUserId().equals(userId)) {
                throw new SecurityException("Blob " + blobUuid + " belongs to another user");
            }

            if (fileReq.size() == null || !fileReq.size().equals(realBlob.getSize())) {
                throw new IllegalArgumentException(
                        "Size mismatch for blob " + blobUuid +
                                ": expected " + realBlob.getSize() + ", got " + fileReq.size()
                );
            }

            String path = normalizeRelativePath(fileReq.path());
            if (!snapshotPaths.add(path)) {
                throw new IllegalArgumentException("Snapshot contains duplicate paths");
            }
        }

        Snapshot snapshot = new Snapshot();
        snapshot.setName(request.name());
        snapshot.setDescription(request.description());
        snapshot.setCreatedAt(Instant.now());
        snapshot.setUserId(userId);

        long totalSize = request.files().stream()
                .mapToLong(SnapshotFileRequest::size)
                .sum();

        snapshot.setTotalSize(totalSize);
        snapshot.setFileCount(request.files().size());

        snapshot = snapshotRepository.save(snapshot);

        for (SnapshotFileRequest fileReq : request.files()) {
            UUID blobUuid = UUID.fromString(fileReq.blobId());
            String path = normalizeRelativePath(fileReq.path());

            BackupFile file = new BackupFile();
            file.setSnapshot(snapshot);
            file.setPath(path);
            file.setBlobId(blobUuid);
            file.setSize(fileReq.size());
            file.setModifiedAt(fileReq.modifiedAt());
            file.setUserId(userId);

            backupFileRepository.save(file);
        }

        return snapshot;
    }

    @Transactional
    public void deleteSnapshot(Long snapshotId, Long userId) {
        Snapshot snapshot = snapshotRepository.findByIdAndUserId(snapshotId, userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Snapshot not found or access denied: " + snapshotId));

        List<BackupFile> files = backupFileRepository.findBySnapshotId(snapshotId);

        // Collect blob IDs before deleting file references
        Set<UUID> blobIds = files.stream()
                .map(BackupFile::getBlobId)
                .collect(Collectors.toSet());

        // Delete references first
        backupFileRepository.deleteAll(files);
        backupFileRepository.flush();

        // Delete blobs that are no longer referenced
        for (UUID blobId : blobIds) {
            if (!backupFileRepository.existsByBlobId(blobId)) {
                BlobMetadata blob = blobRepository.findById(blobId)
                        .orElse(null);

                if (blob != null) {
                    storage.delete(blob.getStorageKey());
                    blobRepository.delete(blob);
                }
            }
        }

        snapshotRepository.delete(snapshot);
    }

    public BlobWithData getBlobWithData(UUID id, Long userId) {
        BlobMetadata blob = blobRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Blob not found: " + id));

        if (!blob.getUserId().equals(userId)) {
            throw new SecurityException("Access denied to blob: " + id);
        }

        try {
            return new BlobWithData(blob, storage.get(blob.getStorageKey()));
        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Failed to read blob data: " + id, e);
        }
    }

    public List<BlobResponse> getUserBlobs(Long userId) {
        List<BlobMetadata> blobs = blobRepository.findByUserId(userId);

        return blobs.stream()
                .map(this::mapToBlobResponse)
                .toList();
    }

    public Snapshot getSnapshot(Long id, Long userId) {
        return snapshotRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Snapshot with id: " + id + " not found or access denied:"));
    }

    public List<BackupFile> getSnapshotFiles(Long snapshotId, Long userId) {
        getSnapshot(snapshotId, userId);
        return backupFileRepository.findBySnapshotIdAndUserId(snapshotId, userId);
    }

    public List<Snapshot> listSnapshots(Long userId) {
        return snapshotRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    private BlobResponse mapToBlobResponse(BlobMetadata blob) {
        return new BlobResponse(
                blob.getId(),
                blob.getMetadata().originalFilename(),
                blob.getSize(),
                blob.getCreatedAt(),
                blob.getStorageKey()
        );
    }

    @Scheduled(fixedDelayString = "${app.storage.orphan-cleanup-interval-ms}")
    @Transactional
    public void deleteExpiredOrphans() {
        Instant cutoff = Instant.now().minus(java.time.Duration.ofHours(orphanRetentionHours));
        for (BlobMetadata blob : blobRepository.findOrphanBlobs(cutoff)) {
            try {
                storage.delete(blob.getStorageKey());
                blobRepository.delete(blob);
            } catch (RuntimeException ignored) {
                // A later scheduled run retries a transient object-storage failure.
            }
        }
    }

    private String normalizeRelativePath(String path) {
        if (path == null || path.isBlank() || path.length() > 512) {
            throw new IllegalArgumentException("Path is empty or too long");
        }
        String normalized = path.replace('\\', '/');
        if (normalized.startsWith("/") || normalized.matches("^[A-Za-z]:/.*")) {
            throw new IllegalArgumentException("Path must be relative");
        }
        for (String segment : normalized.split("/", -1)) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                throw new IllegalArgumentException("Path contains an invalid segment");
            }
        }
        return normalized;
    }

    public record BlobWithData(BlobMetadata metadata, InputStream data) {}
}

