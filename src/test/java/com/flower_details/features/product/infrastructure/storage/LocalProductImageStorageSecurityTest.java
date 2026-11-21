package com.flower_details.features.product.infrastructure.storage;

import com.flower_details.features.product.application.exception.FileStorageException;
import com.flower_details.features.product.presentation.upload.MultipartUploadFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.*;

class LocalProductImageStorageSecurityTest {
    @TempDir Path root;

    private LocalProductImageStorageService storage(long pixels) {
        return new LocalProductImageStorageService(new ProductImageStorageProperties(
                root.toString(), "/api/product-images", 5242880, pixels, "image/png,image/jpeg,image/webp"));
    }

    @Test void rejectsPixelBombFromHeaderBeforeDecoding() throws Exception {
        byte[] png = png();
        // An enormous IHDR with deliberately invalid CRC must be rejected on dimensions,
        // before ImageIO allocates the raster or tries to decode the damaged body.
        java.nio.ByteBuffer.wrap(png, 16, 8).putInt(100000).putInt(100000);
        assertThatThrownBy(() -> storage(25000000).store(upload(png)))
                .isInstanceOf(FileStorageException.class).hasMessageContaining("pixeles");
        assertThat(Files.list(root).toList()).isEmpty();
    }

    @Test void rejectsTraversalAndNonImageFiles() throws Exception {
        Files.writeString(root.resolve("secret.txt"), "private");
        assertThatThrownBy(() -> storage(100).load("secret.txt")).isInstanceOf(FileStorageException.class);
        assertThatThrownBy(() -> storage(100).load("../secret.txt")).isInstanceOf(FileStorageException.class);
        assertThatThrownBy(() -> storage(100).delete("../secret.txt")).isInstanceOf(FileStorageException.class);
        assertThatThrownBy(() -> storage(100).store(upload("<script>alert(1)</script>".getBytes())))
                .isInstanceOf(FileStorageException.class);
    }

    @Test void validImageRoundTripsWithGeneratedName() throws Exception {
        byte[] png = png();
        var stored = storage(100).store(upload(png));
        assertThat(stored.storedFileName()).matches("[0-9a-f-]{36}\\.png");
        assertThat(storage(100).load(stored.storedFileName()).content()).isEqualTo(png);
        storage(100).delete(stored.storedFileName());
        assertThat(Files.exists(root.resolve(stored.storedFileName()))).isFalse();
    }

    private static MultipartUploadFile upload(byte[] bytes) {
        return new MultipartUploadFile(new MockMultipartFile("file", "../../unsafe.png", "image/png", bytes));
    }

    private static byte[] png() throws Exception {
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "png", output);
        return output.toByteArray();
    }
}
