package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.servlet.http.Part;

import java.io.InputStream;

public interface StorageService {

    String upload(Part file);

    void delete(String fileKey);

    String getUrl(String fileKey);

    /**
     * Mở nội dung file đã lưu để stream về client (ảnh minh chứng, chứng từ).
     *
     * @param fileKey khoá file trả về từ {@link #upload(Part)}
     * @return luồng đọc file
     * @throws java.io.UncheckedIOException nếu file không tồn tại hoặc không đọc được
     */
    InputStream open(String fileKey);

    boolean exists(String fileKey);

}
