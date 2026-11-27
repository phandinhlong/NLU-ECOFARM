package jakarta.ecofarm_backend.modules.acttachment.facade;

import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.modules.acttachment.dto.AttachmentFile;
import jakarta.ecofarm_backend.modules.acttachment.dto.CreateEventAttachmentRequest;
import jakarta.ecofarm_backend.modules.acttachment.dto.EventAttachmentResponse;
import jakarta.ws.rs.core.EntityPart;

import java.util.List;

public interface EventAttachmentFacade {

    /**
     * Create a new EventAttachment.
     * Only workers assigned to the batch (BatchAssignment) are allowed to perform this operation.
     *
     * @param request metadata accompanying the file (eventId, GPS, capturedAt, etc.)
     * @param file    uploaded file from multipart/form-data
     * @return BaseResponse containing boolean result (true if successful)
     */
    BaseResponse<Boolean> createAttachment(CreateEventAttachmentRequest request, EntityPart file);

    /**
     * Danh sách ảnh/chứng từ đã tải lên cho một sự kiện canh tác.
     */
    BaseResponse<List<EventAttachmentResponse>> findByEvent(Long eventId);

    /**
     * Mở file đính kèm theo fileKey để stream về client.
     */
    AttachmentFile openFile(String fileKey);
}
