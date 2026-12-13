package jakarta.ecofarm_backend.modules.verification;

import jakarta.ecofarm_backend.common.annotation.RequireRoles;
import jakarta.ecofarm_backend.modules.verification.dto.ProofBundleResponse;
import jakarta.ecofarm_backend.modules.verification.facade.TraceFacade;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

@Path("/v1/ver")
@Produces(MediaType.APPLICATION_JSON)
public class ProofBundleResource {

    @Inject
    private TraceFacade traceFacade;

    @GET
    @Path("/proof-bundle/{code}")
    @RequireRoles({"QUALITY_CONTROL", "ADMIN"})
    public ProofBundleResponse getProofBundle(@PathParam("code") String code) {
        return traceFacade.getProofBundle(code);
    }
}
