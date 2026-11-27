package jakarta.ecofarm_backend.modules.acttachment.dto;

import lombok.Builder;
import lombok.Getter;

import java.io.InputStream;

/**
 * Nội dung file đính kèm dùng để stream về client.
 */
@Getter
@Builder
public class AttachmentFile {

    private final String fileKey;
    private final String fileName;
    private final String mimeType;
    private final InputStream content;
}
