package jakarta.ecofarm_backend.modules.acttachment.dto;

import lombok.Builder;
import lombok.Getter;

import java.io.InputStream;

@Getter
@Builder
public class AttachmentFile {

    private final String fileKey;
    private final String fileName;
    private final String mimeType;
    private final InputStream content;
}
