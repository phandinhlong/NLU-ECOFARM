package jakarta.ecofarm_backend.modules.shipment;

import jakarta.ecofarm_backend.common.annotation.RequireRoles;
import jakarta.ecofarm_backend.common.dto.ActorContext;
import jakarta.ecofarm_backend.modules.shipment.dto.ShipmentCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.infrastructure.security.UserSecurityDetailsPrincipal;
import jakarta.ecofarm_backend.modules.shipment.dto.CreateShipmentRequest;
import jakarta.ecofarm_backend.modules.shipment.dto.ShipmentResponse;
import jakarta.ecofarm_backend.modules.shipment.dto.UpdateShipmentRequest;
import jakarta.ecofarm_backend.modules.shipment.facade.ShipmentFacade;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.security.Principal;
import java.util.List;

@Path("/v1/shipments")
@Tag(name = "Shipment", description = "Quản lý phiếu xuất kho của lô hàng")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ShipmentResource {

    @Inject
    private ShipmentFacade shipmentFacade;

    @Context
    private SecurityContext securityContext;

    @Context
    private HttpServletRequest httpRequest;

    @GET
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER", "QUALITY_CONTROL"})
    @Operation(summary = "Danh sách phiếu xuất kho",
            description = "Lọc theo batchId/status, phân trang theo con trỏ lastIndex.")
    public BaseResponse<CursorPageResponse<ShipmentResponse>> findShipments(@BeanParam ShipmentCriteria criteria) {
        return shipmentFacade.findShipments(criteria);
    }

    @GET
    @Path("/{id}")
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER", "QUALITY_CONTROL"})
    @Operation(summary = "Chi tiết phiếu xuất kho")
    public BaseResponse<ShipmentResponse> findShipment(@PathParam("id") @Positive Long id) {
        return shipmentFacade.findShipment(id);
    }

    @GET
    @Path("/batch/{batchId}")
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER", "QUALITY_CONTROL"})
    @Operation(summary = "Tất cả phiếu xuất kho của một lô")
    public BaseResponse<List<ShipmentResponse>> findShipmentsByBatch(
            @PathParam("batchId") @Positive Long batchId) {
        return shipmentFacade.findShipmentsByBatch(batchId);
    }

    @POST
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER"})
    @Operation(summary = "Tạo phiếu xuất kho",
            description = "Chỉ tạo được cho lô đã ACTIVE (đã neo xong) hoặc đang SHIPPED.")
    public Response createShipment(@Valid CreateShipmentRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(shipmentFacade.createShipment(request, resolveActor()))
                .build();
    }

    @PATCH
    @Path("/{id}")
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER"})
    @Operation(summary = "Sửa phiếu xuất kho (chỉ khi PENDING)")
    public BaseResponse<ShipmentResponse> updateShipment(
            @PathParam("id") @Positive Long id,
            @Valid UpdateShipmentRequest request) {
        return shipmentFacade.updateShipment(id, request, resolveActor());
    }

    @POST
    @Path("/{id}/dispatch")
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER"})
    @Operation(summary = "Xuất kho",
            description = "PENDING -> SHIPPED, ghi shippedAt và chuyển lô ACTIVE -> SHIPPED.")
    public BaseResponse<ShipmentResponse> dispatchShipment(@PathParam("id") @Positive Long id) {
        return shipmentFacade.dispatchShipment(id, resolveActor());
    }

    @POST
    @Path("/{id}/receive")
    @RequireRoles({"ADMIN", "ENGINEER", "PACKER"})
    @Operation(summary = "Xác nhận nơi nhận đã nhận hàng", description = "SHIPPED -> DELIVERED.")
    public BaseResponse<ShipmentResponse> receiveShipment(@PathParam("id") @Positive Long id) {
        return shipmentFacade.receiveShipment(id, resolveActor());
    }

    @POST
    @Path("/{id}/cancel")
    @RequireRoles({"ADMIN", "ENGINEER"})
    @Operation(summary = "Huỷ phiếu xuất kho",
            description = "PENDING/SHIPPED -> CANCELLED; nếu là phiếu cuối của lô đã xuất thì lô trở về ACTIVE.")
    public BaseResponse<ShipmentResponse> cancelShipment(@PathParam("id") @Positive Long id) {
        return shipmentFacade.cancelShipment(id, resolveActor());
    }

    private ActorContext resolveActor() {
        return ActorContext.builder()
                .actorId(resolveActorId())
                .actorName(resolveActorName())
                .ipAddr(resolveClientIp())
                .build();
    }

    private Long resolveActorId() {
        Principal principal = securityContext != null ? securityContext.getUserPrincipal() : null;
        if (principal instanceof UserSecurityDetailsPrincipal details) {
            return details.getId();
        }
        return null;
    }

    private String resolveActorName() {
        Principal principal = securityContext != null ? securityContext.getUserPrincipal() : null;
        return principal != null ? principal.getName() : null;
    }

    private String resolveClientIp() {
        if (httpRequest == null) return null;
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return httpRequest.getRemoteAddr();
    }
}
