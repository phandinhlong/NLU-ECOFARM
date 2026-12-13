package jakarta.ecofarm_backend.modules.user;

import jakarta.ecofarm_backend.common.anotation.RequireRoles;
import jakarta.ecofarm_backend.common.dto.request.CreateUserRequest;
import jakarta.ecofarm_backend.common.dto.request.UserAdminCriteria;
import jakarta.ecofarm_backend.common.dto.request.UserCriteria;
import jakarta.ecofarm_backend.common.dto.request.UserUpdateRequests;
import jakarta.ecofarm_backend.common.dto.response.AdminUserResponse;
import jakarta.ecofarm_backend.common.dto.response.BaseResponse;
import jakarta.ecofarm_backend.common.dto.response.CursorPageResponse;
import jakarta.ecofarm_backend.common.dto.response.PageResponse;
import jakarta.ecofarm_backend.common.dto.response.WorkerSummaryResponse;
import jakarta.ecofarm_backend.modules.user.facade.UserFacade;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.BeanParam;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/v1/users")
@RequireRoles({"ADMIN"})
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    private UserFacade userFacade;

    @GET
    public BaseResponse<CursorPageResponse<WorkerSummaryResponse>> findUsers(@BeanParam UserCriteria criteria) {
        return userFacade.findUsers(criteria);
    }

    @GET
    @Path("/page")
    public BaseResponse<PageResponse<AdminUserResponse>> findUsersPage(@BeanParam UserAdminCriteria criteria) {
        return userFacade.findUsersPage(criteria);
    }

    @GET
    @Path("/{id}")
    public BaseResponse<AdminUserResponse> findUser(@PathParam("id") Long id) {
        return userFacade.findUser(id);
    }

    @POST
    public Response createUser(@Valid CreateUserRequest request) {
        return Response.status(Response.Status.CREATED)
                .entity(userFacade.createUser(request))
                .build();
    }

    @PATCH
    @Path("/{id}")
    public BaseResponse<AdminUserResponse> updateProfile(
            @PathParam("id") Long id,
            @Valid UserUpdateRequests.Profile request) {
        return userFacade.updateProfile(id, request);
    }

    @PUT
    @Path("/{id}/roles")
    public BaseResponse<AdminUserResponse> updateRoles(
            @PathParam("id") Long id,
            @Valid UserUpdateRequests.Roles request) {
        return userFacade.updateRoles(id, request);
    }

    @PATCH
    @Path("/{id}/status")
    public BaseResponse<AdminUserResponse> updateStatus(
            @PathParam("id") Long id,
            @Valid UserUpdateRequests.Status request) {
        return userFacade.updateStatus(id, request);
    }

    @POST
    @Path("/{id}/resend-activation")
    public BaseResponse<Boolean> resendActivation(@PathParam("id") Long id) {
        return userFacade.resendActivation(id);
    }

    @PUT
    @Path("/{id}/password")
    public BaseResponse<Boolean> resetPassword(
            @PathParam("id") Long id,
            @Valid UserUpdateRequests.Password request) {
        return userFacade.resetPassword(id, request);
    }
}
