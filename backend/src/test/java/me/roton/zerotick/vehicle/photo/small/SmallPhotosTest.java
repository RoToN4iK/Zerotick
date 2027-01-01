package me.roton.zerotick.vehicle.photo.small;

import me.roton.zerotick.storage.PhotoStorage;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import software.amazon.awssdk.core.exception.SdkClientException;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class SmallPhotosTest {
    private static final String KEY = "vehicles/42/front.jpeg";
    private static final String SMALL_KEY = "vehicles/42/front-small.jpg";

    private final PhotoStorage storage = mock(PhotoStorage.class);
    private final SmallPhotos smallPhotos = new SmallPhotos(storage);

    @Test
    void isStoredBesideTheOriginal() throws IOException {
        byte[] photo = photo();
        when(storage.read(KEY)).thenReturn(photo);

        assertThat(smallPhotos.create(KEY)).contains(SMALL_KEY);
        verify(storage).write(SMALL_KEY, SmallJpeg.of(photo), "image/jpeg");
    }

    @Test
    void photoThatCannotBeDecodedHasNoSmallOne() {
        when(storage.read(KEY)).thenReturn("not a photo".getBytes());

        assertThat(smallPhotos.create(KEY)).isEmpty();
        verify(storage, never()).write(any(), any(), any());
    }

    @Test
    void storageFailureIsNotFatal() throws IOException {
        when(storage.read(KEY)).thenReturn(photo());
        doThrow(SdkClientException.create("timeout")).when(storage).write(eq(SMALL_KEY), any(), any());

        assertThat(smallPhotos.create(KEY)).isEmpty();
    }

    private static byte[] photo() throws IOException {
        return new ClassPathResource("storage/photo.jpg").getContentAsByteArray();
    }
}
