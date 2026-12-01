package jakarta.ecofarm_backend.modules.acttachment.facade;

import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.modules.acttachment.dto.AttachmentFile;
import jakarta.ecofarm_backend.modules.acttachment.dto.CreateEventAttachmentRequest;
import jakarta.ecofarm_backend.modules.acttachment.dto.EventAttachmentResponse;
import jakarta.ws.rs.core.EntityPart;

import java.util.List;

public interface EventAttachmentFacade {

    BaseResponse<Boolean> createAttachment(CreateEventAttachmentRequest request, EntityPart file);

    BaseResponse<List<EventAttachmentResponse>> findByEvent(Long eventId);

    AttachmentFile openFile(String fileKey);
}
