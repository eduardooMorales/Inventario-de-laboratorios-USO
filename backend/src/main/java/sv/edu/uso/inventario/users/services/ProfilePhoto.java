package sv.edu.uso.inventario.users.services;

import sv.edu.uso.inventario.common.services.ApiException;
import java.util.Base64;

final class ProfilePhoto {
    private static final int MAX_BYTES = 1024 * 1024;

    private ProfilePhoto() {}

    static String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        String photo = value.trim();
        int comma = photo.indexOf(',');
        if (comma < 0) throw invalid();
        String header = photo.substring(0, comma);
        if (!header.equals("data:image/png;base64")
                && !header.equals("data:image/jpeg;base64")
                && !header.equals("data:image/webp;base64")) {
            throw invalid();
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(photo.substring(comma + 1));
        } catch (IllegalArgumentException exception) {
            throw invalid();
        }
        if (bytes.length > MAX_BYTES) {
            throw new ApiException(422, "La fotografía no puede superar 1 MB.");
        }
        boolean valid = switch (header) {
            case "data:image/png;base64" -> startsWith(bytes, new int[]{137, 80, 78, 71, 13, 10, 26, 10});
            case "data:image/jpeg;base64" -> startsWith(bytes, new int[]{255, 216, 255});
            default -> bytes.length >= 12
                    && startsWith(bytes, new int[]{82, 73, 70, 70})
                    && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        };
        if (!valid) throw invalid();
        return photo;
    }

    private static boolean startsWith(byte[] bytes, int[] signature) {
        if (bytes.length < signature.length) return false;
        for (int i = 0; i < signature.length; i++) {
            if ((bytes[i] & 255) != signature[i]) return false;
        }
        return true;
    }

    private static ApiException invalid() {
        return new ApiException(422, "Selecciona una fotografía PNG, JPG o WebP válida.");
    }
}
