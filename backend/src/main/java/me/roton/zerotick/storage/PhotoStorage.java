package me.roton.zerotick.storage;

import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

import java.net.URI;

@Component
public class PhotoStorage {
    private final S3Presigner presigner;
    private final StorageProperties props;

    public PhotoStorage(S3Presigner presigner, StorageProperties props) {
        this.presigner = presigner;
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
}
