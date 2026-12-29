package org.example.e2eencryptedmediaserv.server.repository;

import org.example.e2eencryptedmediaserv.server.model.BlobMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.Instant;
import java.util.UUID;

@Repository
public interface BlobMetadataRepository extends JpaRepository<BlobMetadata, UUID> {
    List<BlobMetadata> findByUserId(Long userId);
    @Query(value = """
    SELECT * FROM blobs b
    WHERE b.created_at < :cutoff
    AND NOT EXISTS (
        SELECT 1 FROM backup_files bf
        WHERE bf.blob_id = b.id
    )
    """, nativeQuery = true)
    List<BlobMetadata> findOrphanBlobs(Instant cutoff);
}
