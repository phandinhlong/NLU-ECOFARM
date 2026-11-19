package jakarta.ecofarm_backend.infrastructure.service.impl;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import jakarta.ecofarm_backend.common.dto.response.ReconciliationItem;
import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.common.util.BlockchainPayloadUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.service.AnchorService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleSnapshotService;
import jakarta.ecofarm_backend.infrastructure.service.ReconciliationService;
import jakarta.ecofarm_backend.modules.blockchain.client.BesuClient;
import jakarta.ecofarm_backend.modules.blockchain.client.BlockchainClient;
import jakarta.ecofarm_backend.modules.blockchain.client.PolygonClient;

@ApplicationScoped
public class ReconciliationServiceImpl implements ReconciliationService {

    @Inject
    private MerkleSnapshotService snapshotService;

    @Inject
    private AnchorService anchorService;

    @Inject
    private BesuClient besuClient;

    @Inject
    private PolygonClient polygonClient;

    @Inject
    private BlockchainConfig config;

    @Override
    public List<ReconciliationItem> reconcileAll() {
        List<MerkleSnapshot> snapshots = snapshotService.findAll();
        List<ReconciliationItem> items = new ArrayList<>();

        for (MerkleSnapshot snapshot : snapshots) {
            List<Anchor> anchors = anchorService.findBySnapshotId(snapshot.getId());

            Anchor privateAnchor = latestAnchor(anchors, false);
            Anchor publicAnchor = latestAnchor(anchors, true);

            String dbRoot = snapshot.getMerkleRoot();
            String privateRoot = readRoot(privateAnchor, false);
            String publicRoot = readRoot(publicAnchor, true);

            ReconciliationItem item = new ReconciliationItem();
            item.setBatchId(snapshot.getBatch() != null ? snapshot.getBatch().getId() : null);
            item.setBatchCode(snapshot.getBatch() != null ? snapshot.getBatch().getBatchCode() : "BATCH-?");
            item.setDbRoot(dbRoot);
            item.setPrivateRoot(privateRoot);
            item.setPublicRoot(publicRoot);
            item.setResult(resolveResult(dbRoot, privateAnchor, privateRoot, publicAnchor, publicRoot));

            items.add(item);
        }

        return items;
    }

    /**
     * Đối soát root trên từng chain với DB. Private chain luôn được neo, public
     * chain chỉ có khi lô publishPublic. Trả "OK" khi mọi root hiện có đều khớp;
     * ngược lại trả mã MISMATCH tương ứng để bộ lọc onlyMismatch hoạt động.
     */
    private String resolveResult(String dbRoot,
                                 Anchor privateAnchor, String privateRoot,
                                 Anchor publicAnchor, String publicRoot) {
        if (privateAnchor == null || privateRoot == null) {
            return "MISMATCH_DB_PRIVATE";
        }
        if (dbRoot == null || !dbRoot.equalsIgnoreCase(privateRoot)) {
            return "MISMATCH_DB_PRIVATE";
        }
        if (publicAnchor != null) {
            if (publicRoot == null || dbRoot == null || !dbRoot.equalsIgnoreCase(publicRoot)) {
                return "MISMATCH_DB_PUBLIC";
            }
        }
        return "OK";
    }

    /** Đọc Merkle root thật từ calldata của anchor trên chain tương ứng. */
    private String readRoot(Anchor anchor, boolean publicChain) {
        if (anchor == null || anchor.getTxHash() == null || anchor.getTxHash().isBlank()) {
            return null;
        }
        try {
            BlockchainClient client = publicChain ? polygonClient : besuClient;
            String input = client.getTransactionInput(anchor.getTxHash());
            return BlockchainPayloadUtil.extractMerkleRootFromInput(input);
        } catch (Exception e) {
            System.err.println("Không đọc được root từ tx " + anchor.getTxHash()
                    + " trên chain " + (publicChain ? "public" : "private") + ": " + e.getMessage());
            return null;
        }
    }

    /** public=true chọn anchor Polygon, public=false chọn anchor Besu (hoặc legacy chainId=null). */
    private Anchor latestAnchor(List<Anchor> anchors, boolean publicChain) {
        if (anchors == null) {
            return null;
        }
        return anchors.stream()
                .filter(a -> publicChain
                        ? BlockchainChainUtil.isPublicChain(a.getChainId(), config)
                        : BlockchainChainUtil.isPrivateChain(a.getChainId(), config))
                .max(Comparator.comparing(a -> a.getId() != null ? a.getId() : Long.MIN_VALUE))
                .orElse(null);
    }
}
