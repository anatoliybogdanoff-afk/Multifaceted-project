package ru.mephi.personalspace.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

@Service
public class ImageService {
    public String updateImage(String oldValue, MultipartFile file, boolean remove) {
        if (file == null || file.isEmpty()) return remove ? null : oldValue;
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new IllegalArgumentException("Изображение не должно превышать 5 МБ.");
        }
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(file.getBytes()))) {
            if (input == null) throw new IllegalArgumentException("Некорректное изображение.");
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IllegalArgumentException("Разрешены PNG и JPEG.");
            var reader = readers.next();
            try {
                reader.setInput(input);
                String format = reader.getFormatName();
                boolean png = format.equalsIgnoreCase("png");
                if (!png && !format.equalsIgnoreCase("jpeg") && !format.equalsIgnoreCase("jpg")) {
                    throw new IllegalArgumentException("Разрешены PNG и JPEG.");
                }
                if (reader.getWidth(0) > 4000 || reader.getHeight(0) > 4000) {
                    throw new IllegalArgumentException("Максимальный размер — 4000 × 4000 пикселей.");
                }
                var image = reader.read(0);
                var output = new ByteArrayOutputStream();
                if (!ImageIO.write(image, png ? "png" : "jpeg", output)) {
                    throw new IllegalArgumentException("Не удалось обработать изображение.");
                }
                if (output.size() > 8 * 1024 * 1024) {
                    throw new IllegalArgumentException("Изображение слишком большое после обработки.");
                }
                return "data:image/" + (png ? "png" : "jpeg") + ";base64,"
                        + Base64.getEncoder().encodeToString(output.toByteArray());
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Не удалось прочитать изображение.");
        }
    }
}
