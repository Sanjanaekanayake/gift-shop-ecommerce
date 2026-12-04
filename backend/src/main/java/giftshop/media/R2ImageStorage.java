package giftshop.media;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.net.URI;
import java.util.Optional;

/**
 * Keeps images in a Cloudflare R2 bucket through its S3-compatible API, so production pictures do not
 * depend on the server's disk. The bucket stays private: the backend serves the pictures (and Nginx /
 * Cloudflare cache them), so their addresses are the same as in development.
 */
class R2ImageStorage implements ImageStorage, AutoCloseable {

    private final S3Client client;
    private final String bucket;

    R2ImageStorage(MediaProperties.R2 settings) {
        this.bucket = settings.bucket();
        this.client = S3Client.builder()
                .endpointOverride(URI.create(settings.endpoint()))
                .region(Region.of("auto"))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(settings.accessKeyId(), settings.secretAccessKey())))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                // R2 does not support every checksum newer SDKs send by default.
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }

    @Override
    public void save(String key, byte[] content) {
        client.putObject(request -> request.bucket(bucket).key(key).contentType(contentType(key)), RequestBody.fromBytes(content));
    }

    @Override
    public Optional<Resource> load(String key) {
        try {
            byte[] content = client.getObjectAsBytes(request -> request.bucket(bucket).key(key)).asByteArray();
            return Optional.of(new ByteArrayResource(content));
        } catch (NoSuchKeyException missing) {
            return Optional.empty();
        }
    }

    @Override
    public void delete(String key) {
        client.deleteObject(request -> request.bucket(bucket).key(key));
    }

    @Override
    public void close() {
        client.close();
    }

    private static String contentType(String key) {
        return key.endsWith(".png") ? "image/png" : "image/jpeg";
    }
}
