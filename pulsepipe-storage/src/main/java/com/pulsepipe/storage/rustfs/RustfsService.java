package com.pulsepipe.storage.rustfs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * S3-compatible access to RustFS via AWS SDK for Java v2.
 *
 * <p>The bucket itself is created by the {@code rustfs-bucket-init} one-shot
 * container (idempotent, {@code rc bucket create --ignore-existing}). This
 * service only checks for its existence — the backend never auto-creates
 * buckets.</p>
 */
public class RustfsService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RustfsService.class);

    private final RustfsProperties props;
    /** 仅在凭据已配置时构建；未配置时为 null，访问需经 {@link #client()}。 */
    private final S3Client s3;
    private final AtomicBoolean bucketPresent = new AtomicBoolean(false);

    public RustfsService(RustfsProperties props) {
        this.props = props;
        // 凭据缺失时延迟到使用时才报错，允许应用在未配置存储的情况下启动
        this.s3 = isConfigured() ? buildClient() : null;
    }

    private S3Client buildClient() {
        return S3Client.builder()
                .endpointOverride(URI.create(props.getEndpoint()))
                .region(Region.US_EAST_1) // RustFS ignores region but SDK requires one
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(props.getAccessKey(), props.getSecretKey())))
                .forcePathStyle(true) // S3-compatible object stores use path-style addressing
                .serviceConfiguration(software.amazon.awssdk.services.s3.S3Configuration.builder()
                        .chunkedEncodingEnabled(false)
                        .build())
                .build();
    }

    /** @return 已配置的 S3Client；未配置时抛出带清晰信息的异常。 */
    private S3Client client() {
        if (s3 == null) {
            throw new IllegalStateException(
                    "RustFS is not configured: accessKey/secretKey must be set (pulsepipe.rustfs.*)");
        }
        return s3;
    }

    /** @return true if the configured bucket exists (cached after first check). */
    public boolean bucketExists(boolean refresh) {
        if (!refresh && bucketPresent.get()) {
            return true;
        }
        try {
            client().headBucket(HeadBucketRequest.builder().bucket(props.getBucket()).build());
            bucketPresent.set(true);
            return true;
        } catch (NoSuchBucketException e) {
            bucketPresent.set(false);
            return false;
        } catch (Exception e) {
            bucketPresent.set(false);
            throw new IllegalStateException("Failed to check RustFS bucket '" + props.getBucket() + "': " + e.getMessage(), e);
        }
    }

    public void upload(String key, byte[] data, String contentType) {
        client().putObject(PutObjectRequest.builder()
                        .bucket(props.getBucket())
                        .key(key)
                        .contentType(contentType == null ? "application/octet-stream" : contentType)
                        .build(),
                RequestBody.fromBytes(data));
    }

    public byte[] download(String key) {
        ResponseBytes<GetObjectResponse> bytes =
                client().getObjectAsBytes(GetObjectRequest.builder().bucket(props.getBucket()).key(key).build());
        return bytes.asByteArray();
    }

    /**
     * Round-trip integrity check: upload a probe object, download it back and
     * compare byte-for-byte.
     *
     * @return the downloaded bytes
     */
    public byte[] roundTripCheck(String key, byte[] payload) {
        upload(key, payload, "application/octet-stream");
        byte[] downloaded = download(key);
        if (!java.util.Arrays.equals(payload, downloaded)) {
            throw new IllegalStateException("RustFS round-trip check failed: downloaded bytes differ from uploaded payload");
        }
        log.info("RustFS round-trip check OK (bucket={}, key={}, {} bytes)", props.getBucket(), key, payload.length);
        return downloaded;
    }

    public boolean isConfigured() {
        return props.getAccessKey() != null && !props.getAccessKey().isBlank()
                && props.getSecretKey() != null && !props.getSecretKey().isBlank();
    }

    public String getBucket() {
        return props.getBucket();
    }

    public String getEndpoint() {
        return props.getEndpoint();
    }

    @Override
    public void close() {
        if (s3 != null) {
            s3.close();
        }
    }
}
