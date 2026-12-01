package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.servlet.http.Part;

import java.io.InputStream;

public interface StorageService {

    String upload(Part file);

    void delete(String fileKey);

    String getUrl(String fileKey);

    InputStream open(String fileKey);

    boolean exists(String fileKey);

}
