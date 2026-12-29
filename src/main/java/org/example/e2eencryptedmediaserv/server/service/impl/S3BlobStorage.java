package org.example.e2eencryptedmediaserv.server.service.impl;

import io.minio.*;
import jakarta.annotation.PostConstruct;
import org.example.e2eencryptedmediaserv.server.service.BlobStorage;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.io.InputStream;
import java.util.UUID;

@Primary
@Service
public class S3BlobStorage implements BlobStorage {

    private final MinioClient s3Client;
    private final String bucketName;
    private final boolean createBucket;

    public S3BlobStorage(
            @Value("${storage.s3.endpoint}")   String url,
            @Value("${storage.s3.access-key}") String accessKey,
            @Value("${storage.s3.secret-key}") String secretKey,
            @Value("${storage.s3.bucket}")     String bucketName,
            @Value("${storage.s3.region:}")    String region,
            @Value("${app.storage.create-bucket:false}") boolean createBucket
    ) {
        this.bucketName = bucketName;

        MinioClient.Builder builder = MinioClient.builder()
                .endpoint(url)
                .credentials(accessKey, secretKey);

        if (region != null && !region.isBlank()) {
            builder.region(region);
        }

        this.s3Client = builder.build();
        this.createBucket = createBucket;
    }

    @PostConstruct
    public void init() throws Exception {
        try {
            boolean exists = s3Client.bucketExists(
                    BucketExistsArgs.builder().bucket(bucketName).build()
            );
            if (!exists && createBucket) {
                s3Client.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
            } else if (!exists) {
                throw new IllegalStateException("Configured storage bucket does not exist: " + bucketName);
            }
        } catch (Exception e) {
            throw new RuntimeException("Object storage initialization failed for bucket=" + bucketName +
                    ", cause=" + e.getClass().getName() +
                    ": " + e.getMessage(), e);
        }
    }

    @Override
    public String put(UUID blobId, InputStream stream, Long userId) {
        String key = "user-" + userId + "/blobs/" + blobId.toString();
        try {
            s3Client.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(key)
                            .stream(stream, -1, 10485760)
                            .contentType("application/octet-stream")
                            .build()
            );
            return key;
        } catch (Exception e) {
            throw new RuntimeException("Failed to upload blob to MinIO: " + blobId + ", bucket: " + bucketName, e);
        }
    }

    @Override
    public InputStream get(String storageKey) {
        try {
            return s3Client.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucketName)
                            .object(storageKey)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException(
                    "Failed to get blob from storage. Key: " + storageKey, e
            );
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            s3Client.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(storageKey)
                            .build()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to delete the blob");
        }
    }
}
