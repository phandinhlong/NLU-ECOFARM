package jakarta.ecofarm_backend.modules.blockchain.facade.impl;

import jakarta.ecofarm_backend.common.dto.response.PublicTrace;
import jakarta.ecofarm_backend.common.dto.response.VerifyResult;
import jakarta.ecofarm_backend.modules.blockchain.facade.VerificationFacade;
import jakarta.ecofarm_backend.modules.ver.facade.TraceFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

@ApplicationScoped
public class VerificationFacadeImpl implements VerificationFacade {

    @Inject
    private TraceFacade traceFacade;

    @Override
    public PublicTrace getPublicTrace(String code) {
        return traceFacade.getTrace(code);
    }

    @Override
    public PublicTrace getPublicTrace(String code, String clientIp, String userAgent) {
        return traceFacade.getTrace(code, clientIp, userAgent);
    }

    @Override
    public VerifyResult verifyTrace(String code) {
        return traceFacade.verifyTrace(code);
    }
}
