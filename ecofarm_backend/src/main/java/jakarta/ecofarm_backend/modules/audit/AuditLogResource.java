package jakarta.ecofarm_backend.modules.audit;

import jakarta.ecofarm_backend.common.annotation.RequireRoles;
import jakarta.ecofarm_backend.common.dto.request.AuditLogCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.AuditLogResponse;
import jakarta.ecofarm_backend.modules.audit.facade.AuditLogFacade;
import jakarta.inject.Inject;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/v1/audit-logs")
@RequireRoles({"ADMIN"})
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuditLogResource {

    @Inject
    private AuditLogFacade auditLogFacade;

    @GET
    public BaseResponse<PageResponse<AuditLogResponse>> findLogs(@BeanParam AuditLogCriteria criteria) {
        return auditLogFacade.findLogs(criteria);
    }

    @GET
    @Path("/filter-options")
    public BaseResponse<AuditLogFacade.AuditLogFilterOptions> findFilterOptions() {
        return auditLogFacade.findFilterOptions();
    }

    @GET
    @Path("/{id}")
    public BaseResponse<AuditLogResponse> findLog(@PathParam("id") Long id) {
        return auditLogFacade.findLog(id);
    }
}
