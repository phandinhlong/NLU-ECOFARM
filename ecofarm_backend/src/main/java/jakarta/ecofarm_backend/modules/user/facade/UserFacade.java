package jakarta.ecofarm_backend.modules.user.facade;

import jakarta.ecofarm_backend.common.dto.request.CreateUserRequest;
import jakarta.ecofarm_backend.common.dto.request.UserAdminCriteria;
import jakarta.ecofarm_backend.common.dto.request.UserCriteria;
import jakarta.ecofarm_backend.common.dto.request.UserUpdateRequests;
import jakarta.ecofarm_backend.common.dto.response.AdminUserResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.WorkerSummaryResponse;

public interface UserFacade {

    BaseResponse<CursorPageResponse<WorkerSummaryResponse>> findUsers(UserCriteria criteria);

    BaseResponse<PageResponse<AdminUserResponse>> findUsersPage(UserAdminCriteria criteria);

    BaseResponse<AdminUserResponse> findUser(Long id);

    BaseResponse<AdminUserResponse> createUser(CreateUserRequest request);

    BaseResponse<AdminUserResponse> updateProfile(Long id, UserUpdateRequests.Profile request);

    BaseResponse<AdminUserResponse> updateRoles(Long id, UserUpdateRequests.Roles request);

    BaseResponse<AdminUserResponse> updateStatus(Long id, UserUpdateRequests.Status request);

    BaseResponse<Boolean> resetPassword(Long id, UserUpdateRequests.Password request);

    BaseResponse<Boolean> resendActivation(Long id);
}
