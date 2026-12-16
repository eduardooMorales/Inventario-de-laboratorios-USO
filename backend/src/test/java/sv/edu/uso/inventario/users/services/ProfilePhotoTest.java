package sv.edu.uso.inventario.users.services;

import org.junit.jupiter.api.Test;
import sv.edu.uso.inventario.common.services.ApiException;
import java.util.Base64;
import static org.junit.jupiter.api.Assertions.*;

class ProfilePhotoTest {
    private static final String PNG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAusB9Wl6xS8AAAAASUVORK5CYII=";

    @Test void acceptsPngAndEmptyRemoval() {
        assertEquals(PNG, ProfilePhoto.normalize(PNG));
        assertNull(ProfilePhoto.normalize(""));
        assertNull(ProfilePhoto.normalize(null));
    }

    @Test void rejectsUnsupportedOrMalformedContent() {
        for (String value : new String[]{"https://example.invalid/photo.png",
                "data:image/svg+xml;base64,AAAA", "data:image/png;base64,%%%",
                PNG.replace("image/png", "image/jpeg")}) {
            assertEquals(422, assertThrows(ApiException.class, () -> ProfilePhoto.normalize(value)).getStatus());
        }
    }

    @Test void rejectsDecodedImageLargerThanOneMegabyte() {
        byte[] bytes = new byte[1024 * 1024 + 1];
        int[] signature = {137, 80, 78, 71, 13, 10, 26, 10};
        for (int i = 0; i < signature.length; i++) bytes[i] = (byte) signature[i];
        String image = "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
        assertThrows(ApiException.class, () -> ProfilePhoto.normalize(image));
    }
}
