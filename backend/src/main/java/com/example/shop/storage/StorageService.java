package com.example.shop.storage;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;

import lombok.extern.slf4j.Slf4j;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** S3 (LocalStack in dev). Keys under public/ are world-readable; everything else is reached through presigned URLs. */
@Slf4j
@Service
public class StorageService {
    private final S3Client s3;
    private final S3Presigner presigner;
    private final AppProperties.S3 config;

    public StorageService(AppProperties props) {
        this.config = props.s3();
        var credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create(config.accessKeyId(), config.secretAccessKey()));
        this.s3 = S3Client.builder().endpointOverride(config.endpoint()).region(Region.of(config.region()))
                .credentialsProvider(credentials).forcePathStyle(true).build();
        this.presigner = S3Presigner.builder().endpointOverride(config.endpoint()).region(Region.of(config.region()))
                .credentialsProvider(credentials)
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    private enum ImageType {
        JPEG("jpg", "image/jpeg", new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF }),
        PNG("png", "image/png", new byte[] { (byte) 0x89, 'P', 'N', 'G' }),
        WEBP("webp", "image/webp", new byte[] { 'R', 'I', 'F', 'F' });

        final String extension;
        final String contentType;
        final byte[] magic;

        ImageType(String extension, String contentType, byte[] magic) {
            this.extension = extension;
            this.contentType = contentType;
            this.magic = magic;
        }

        /** Sniffs the bytes rather than trusting the client's Content-Type. */
        static ImageType of(byte[] bytes) {
            for (ImageType type : values()) {
                boolean webpTail = type != WEBP || (bytes.length >= 12 && new String(bytes, 8, 4).equals("WEBP"));
                if (bytes.length >= type.magic.length && Arrays.equals(bytes, 0, type.magic.length, type.magic, 0, type.magic.length) && webpTail) {
                    return type;
                }
            }
            throw new AppException(ErrorCode.INVALID_FILE, "Upload a JPEG, PNG or WebP image");
        }
    }

    /** Stores a JPEG, PNG or WebP upload at public/{folder}/{random}.{ext} and returns its key. */
    public String putPublicImage(String folder, MultipartFile file) {
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new AppException(ErrorCode.INVALID_FILE, "Could not read the upload");
        }
        ImageType type = ImageType.of(bytes);
        String key = AppProperties.S3.PUBLIC_PREFIX + folder + "/" + UUID.randomUUID() + "." + type.extension;
        put(key, bytes, type.contentType);
        return key;
    }

    public void put(String key, byte[] bytes, String contentType) {
        s3.putObject(b -> b.bucket(config.bucket()).key(key).contentType(contentType), RequestBody.fromBytes(bytes));
    }

    public String publicUrl(String key) {
        return config.publicUrl(key);
    }

    public String presignedUrl(String key, Duration ttl) {
        return presigner.presignGetObject(b -> b.signatureDuration(ttl).getObjectRequest(o -> o.bucket(config.bucket()).key(key)))
                .url().toString();
    }

    public void delete(String key) {
        s3.deleteObject(b -> b.bucket(config.bucket()).key(key));
    }

    public void deleteAllUnder(String prefix) {
        s3.listObjectsV2Paginator(b -> b.bucket(config.bucket()).prefix(prefix)).contents().forEach(object -> delete(object.key()));
    }

    public void deleteQuietly(String key) {
        if (key == null) {
            return;
        }
        try {
            delete(key);
        } catch (RuntimeException e) {
            log.warn("Could not delete s3://{}/{}: {}", config.bucket(), key, e.getMessage());
        }
    }
}
