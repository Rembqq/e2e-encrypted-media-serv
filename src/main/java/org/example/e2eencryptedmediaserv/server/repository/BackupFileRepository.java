package org.example.e2eencryptedmediaserv.server.repository;

import org.example.e2eencryptedmediaserv.server.model.BackupFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BackupFileRepository extends JpaRepository<BackupFile, Long> {
    List<BackupFile> findBySnapshotIdAndUserId(Long snapshotId, Long userId);
    List<BackupFile> findBySnapshotId(Long snapshotId);
    boolean existsByBlobId(UUID blobId);
}
