package jakarta.ecofarm_backend.modules.audit.facade;

import jakarta.ecofarm_backend.common.dto.request.AuditLogCriteria;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.AuditLogResponse;

import java.util.List;

public interface AuditLogFacade {

    BaseResponse<PageResponse<AuditLogResponse>> findLogs(AuditLogCriteria criteria);

    BaseResponse<AuditLogResponse> findLog(Long id);

    BaseResponse<AuditLogFilterOptions> findFilterOptions();

    record AuditLogFilterOptions(List<String> actions, List<String> entities) {
    }
}
