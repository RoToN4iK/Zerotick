package me.roton.zerotick.vehicle.photo.small;

import me.roton.zerotick.storage.PhotoStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Optional;

@Component
public class SmallPhotos {
    private static final Logger log = LoggerFactory.getLogger(SmallPhotos.class);

    private final PhotoStorage storage;

    public SmallPhotos(PhotoStorage storage) {
        this.storage = storage;
    }

    public Optional<String> create(String key) {
        String smallKey = StringUtils.stripFilenameExtension(key) + "-small.jpg";

        try {
            storage.write(smallKey, shrink(storage.read(key)), "image/jpeg");
            return Optional.of(smallKey);
        } catch (IOException | RuntimeException e) {
            log.warn("No small photo for {}: {}", key, e.toString());
            return Optional.empty();
        }
    }

    // One at a time: an unpacked photo takes tens of megabytes
    private synchronized byte[] shrink(byte[] photo) throws IOException {
        return SmallJpeg.of(photo);
    }
}
