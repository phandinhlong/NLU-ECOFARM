package jakarta.ecofarm_backend.modules.acttachment;

import jakarta.ecofarm_backend.common.anotation.RequireRoles;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.enums.ErrorCode;
import jakarta.ecofarm_backend.common.exception.InternalServerException;
import jakarta.ecofarm_backend.modules.acttachment.dto.AttachmentFile;
import jakarta.ecofarm_backend.modules.acttachment.dto.CreateEventAttachmentRequest;
import jakarta.ecofarm_backend.modules.acttachment.dto.EventAttachmentResponse;
import jakarta.ecofarm_backend.modules.acttachment.facade.EventAttachmentFacade;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.EntityPart;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.resteasy.annotations.providers.multipart.MultipartForm;
import org.jboss.resteasy.plugins.providers.multipart.InputPart;

import java.io.IOException;
import java.util.List;

@Path("/v1/event-attachments")
@Tag(name = "Event attachments", description = "Cultivation event attachment management")
@RequireRoles(value = {"ADMIN", "ENGINEER", "QUALITY_CONTROL"})
@Produces(MediaType.APPLICATION_JSON)
public class EventAttachmentResource {

    @Inject
    private EventAttachmentFacade eventAttachmentFacade;

    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Operation(summary = "Create attachment for cultivation event")
    public BaseResponse<Boolean> createAttachment(
            @Valid @MultipartForm CreateEventAttachmentRequest request) {

        return eventAttachmentFacade.createAttachment(request, toEntityPart(request.getFile()));
    }

    /**
     * Chuyển part nhận được từ multipart/form-data sang {@link EntityPart}
     * để facade xử lý thống nhất (MIME type, tên file, nội dung).
     */
    private static EntityPart toEntityPart(InputPart part) {
        if (part == null) {
            return null;
        }
        try {
            EntityPart.Builder builder = EntityPart.withName("file")
                    .fileName(part.getFileName())
                    .content(part.getBody());
            if (part.getMediaType() != null) {
                builder.mediaType(part.getMediaType());
            }
            return builder.build();
        } catch (IOException e) {
            throw new InternalServerException(ErrorCode.FILE_READ_ERROR, e);
        }
    }

    @GET
    @Operation(summary = "List attachments of a cultivation event",
            description = "Trả danh sách ảnh/chứng từ đã tải lên kèm fileUrl để xem trực tiếp.")
    public BaseResponse<List<EventAttachmentResponse>> findByEvent(
            @QueryParam("eventId")
            @NotNull(message = "eventId is required")
            @Positive(message = "eventId must be positive")
            Long eventId) {

        return eventAttachmentFacade.findByEvent(eventId);
    }

    @GET
    @Path("/files/{fileKey}")
    @Produces({MediaType.WILDCARD})
    @Operation(summary = "Download an attachment file",
            description = "Stream nội dung file đính kèm theo fileKey (dùng cho thẻ <img> hoặc tải về).")
    public Response download(@PathParam("fileKey") String fileKey) {
        AttachmentFile file = eventAttachmentFacade.openFile(fileKey);
        String contentType = file.getMimeType() != null ? file.getMimeType() : MediaType.APPLICATION_OCTET_STREAM;
        return Response.ok(file.getContent(), contentType)
                .header("Content-Disposition", "inline; filename=\"" + file.getFileName() + "\"")
                .build();
    }
}
