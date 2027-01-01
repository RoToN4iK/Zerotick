package me.roton.zerotick.storage;

import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

import java.net.URI;

@Component
public class PhotoStorage {
    private final S3Presigner presigner;
    private final S3Client client;
    private final StorageProperties props;

    public PhotoStorage(S3Presigner presigner, S3Client client, StorageProperties props) {
        this.presigner = presigner;
        this.client = client;
        this.props = props;
    }

    public URI uploadUrl(String key, String contentType, long size) {
        PresignedPutObjectRequest signed = presigner.presignPutObject(presign -> presign
            .signatureDuration(props.uploadTtl())
            .putObjectRequest(put -> put
                .bucket(props.bucket())
                .key(key)
                .contentType(contentType)
                .contentLength(size)
            )
        );

        return URI.create(signed.url().toString());
    }

    public URI publicUrl(String key) {
        return URI.create(String.format("%s/%s", props.publicUrl(), key));
    }

    public boolean exists(String key) {
        try {
            client.headObject(head -> head.bucket(props.bucket()).key(key));
        } catch (NoSuchKeyException e) {
            return false;
        }

        return true;
    }

    public byte[] read(String key) {
        return client.getObjectAsBytes(get -> get.bucket(props.bucket()).key(key)).asByteArray();
    }

    public void write(String key, byte[] content, String contentType) {
        client.putObject(
            put -> put.bucket(props.bucket()).key(key).contentType(contentType),
            RequestBody.fromBytes(content)
        );
    }
}
