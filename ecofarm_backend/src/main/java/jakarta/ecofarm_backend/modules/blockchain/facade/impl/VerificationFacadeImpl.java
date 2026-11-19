package jakarta.ecofarm_backend.modules.blockchain.facade.impl;

import jakarta.ecofarm_backend.common.dto.response.PublicTrace;
import jakarta.ecofarm_backend.common.dto.response.VerifyResult;
import jakarta.ecofarm_backend.modules.blockchain.facade.VerificationFacade;
import jakarta.ecofarm_backend.modules.ver.facade.TraceFacade;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Cầu nối cho web cũ ({@code /api/v1/block-chain/public/trace/...}).
 *
 * <p>Toàn bộ logic tra cứu/xác thực được chuyển sang {@link TraceFacade} để chỉ
 * còn một nguồn sự thật, đọc Merkle root thật từ transaction calldata thay vì
 * suy ra từ trạng thái DB.</p>
 */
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
