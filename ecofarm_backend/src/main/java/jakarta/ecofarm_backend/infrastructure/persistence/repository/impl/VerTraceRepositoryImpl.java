package jakarta.ecofarm_backend.infrastructure.persistence.repository.impl;

import jakarta.ecofarm_backend.infrastructure.persistence.repository.SnapshotData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.VerTraceRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CertificateData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceEventData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QcMetricData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.RecallData;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Greenhouse;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Recall;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Variety;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.RecallRepository;
import jakarta.ecofarm_backend.infrastructure.service.QrTokenCodec;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Stateless
public class VerTraceRepositoryImpl implements VerTraceRepository {

    @PersistenceContext
    private EntityManager em;

    @Inject
    private QrCodeRepository qrCodeRepository;

    @Inject
    private CultivationEventRepository cultivationEventRepository;

    @Inject
    private RecallRepository recallRepository;

    @Inject
    private AnchorRepository anchorRepository;

    @Inject
    private QrTokenCodec qrTokenCodec;

    @Inject
    private BlockchainConfig blockchainConfig;

    @Override
    public TraceData load(String code) {
        QrCode qr = qrCodeRepository.findByCode(code);
        if (qr == null) {
            return null;
        }

        TraceData data = TraceData.builder()
                .code(qr.getCode())
                .serial(qr.getSerial())
                .qrStatus(qr.getStatus() == null ? null : qr.getStatus().name())
                .signingKid(qr.getSigningKid())
                .signedPayload(qr.getSignedPayload())
                .signature(qr.getSignature())
                .signedAt(qr.getSignedAt())
                .signatureAlg(qr.getSignatureAlg())
                .build();

        PackageEntity pkg = qr.getPkg();
        if (pkg != null) {
            data.setPackageCode(pkg.getPackageCode());
            Batch batch = pkg.getBatch();
            if (batch != null) {
                data.setBatchStatus(batch.getStatus() == null ? null : batch.getStatus().name());
                fillBatch(data, batch, qr);
            }
        }
        return data;
    }

    private void fillBatch(TraceData data, Batch batch, QrCode qr) {
        data.setBatchId(batch.getId());
        data.setBatchCode(batch.getBatchCode());
        data.setBatchStatus(batch.getStatus() == null ? null : batch.getStatus().name());
        data.setSowDate(batch.getSowDate() != null ? batch.getSowDate().toString() : null);
        data.setHarvestDate(batch.getHarvestDate() != null ? batch.getHarvestDate().toString() : null);
        data.setActivatedAt(batch.getActivatedAt());
        data.setSaltEnc(batch.getSaltEnc());
        data.setBatchActive(batch.isActive());
        data.setPublishPublic(batch.isPublishPublic());

        Greenhouse greenhouse = batch.getGreenhouse();
        if (greenhouse != null) {
            data.setGreenhouseId(greenhouse.getId());
            data.setGreenhouseCode(greenhouse.getCode());
            data.setGreenhouseName(greenhouse.getName());
            data.setCertificates(findCertificatesByGreenhouseId(greenhouse.getId()));
        }

        Variety variety = batch.getVariety();
        if (variety != null) {
            data.setVarietyCode(variety.getCode());
            data.setVarietyName(variety.getName());
        }

        List<CultivationEvent> events = cultivationEventRepository.findByBatchIdOrderBySeqAsc(batch.getId());
        data.setEvents(events);
        data.setTimeline(mapTimeline(events));
        data.setMetrics(findLatestQcByBatchId(batch.getId()));

        List<Recall> recalls = recallRepository.findByBatchId(batch.getId());
        data.setRecalls(mapRecalls(recalls));
        data.setRecalled(recalls != null && !recalls.isEmpty());

        SnapshotData snapshot = findSnapshotForTrace(batch.getId(), qr);
        if (snapshot != null) {
            data.setMerkleRoot(snapshot.getMerkleRoot());
            data.setLeafCount(snapshot.getLeafCount());
            data.setSnapshotId(snapshot.getId());
            data.setAnchors(mapAnchors(anchorRepository.findBySnapshotId(snapshot.getId())));
        }
    }

    private SnapshotData findSnapshotForTrace(Long batchId, QrCode qr) {
        if (qr.getSignedPayload() != null && !qr.getSignedPayload().isBlank()) {
            try {
                String payloadRoot = qrTokenCodec.parse(qr.getSignedPayload()).rootHex();
                SnapshotData matched = findSnapshotByBatchIdAndMerkleRoot(batchId, payloadRoot);
                if (matched != null) {
                    return matched;
                }
            } catch (IllegalArgumentException ignored) {

            }
        }
        return findLatestSnapshotByBatchId(batchId);
    }

    private SnapshotData findSnapshotByBatchIdAndMerkleRoot(Long batchId, String merkleRoot) {
        return em.createQuery(
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.SnapshotData(s.id, s.merkleRoot, s.leafCount) "
                        + "from MerkleSnapshot s where s.batch.id = :batchId "
                        + "and lower(s.merkleRoot) = lower(:merkleRoot) order by s.id desc",
                SnapshotData.class)
                .setParameter("batchId", batchId)
                .setParameter("merkleRoot", merkleRoot)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    private List<TraceEventData> mapTimeline(List<CultivationEvent> events) {
        List<TraceEventData> timeline = new ArrayList<>();
        if (events == null) {
            return timeline;
        }
        for (CultivationEvent e : events) {
            Long recordedById = e.getRecordedBy() != null ? e.getRecordedBy().getId() : null;
            timeline.add(TraceEventData.builder()
                    .seq(e.getSeq())
                    .eventType(e.getEventType() == null ? null : e.getEventType().name())
                    .status(e.getStatus() == null ? null : e.getStatus().name())
                    .recordedAt(e.getRecordedAt())
                    .eventHash(e.getEventHash())
                    .actorRef(recordedById != null ? "usr_" + recordedById : null)
                    .build());
        }
        return timeline;
    }

    private List<RecallData> mapRecalls(List<Recall> recalls) {
        List<RecallData> result = new ArrayList<>();
        if (recalls == null) {
            return result;
        }
        for (Recall r : recalls) {
            result.add(RecallData.builder()
                    .reason(r.getReason())
                    .createdAt(r.getCreatedAt())
                    .revokeTxHash(r.getRevokeTxHash())
                    .build());
        }
        return result;
    }

    private List<AnchorData> mapAnchors(List<Anchor> anchors) {
        List<AnchorData> result = new ArrayList<>();
        if (anchors == null) {
            return result;
        }
        for (Anchor a : anchors) {
            result.add(AnchorData.builder()
                    .id(a.getId())
                    .snapshotId(a.getSnapshot() != null ? a.getSnapshot().getId() : null)
                    .chainId(a.getChainId())
                    .contractAddress(a.getContractAddress())
                    .txHash(a.getTxHash())
                    .blockNumber(a.getBlockNumber())
                    .confirmations(a.getConfirmations())
                    .status(a.getStatus() == null ? null : a.getStatus().name())
                    .anchoredAt(a.getAnchoredAt())
                    .explorerUrl(a.getExplorerUrl())
                    .requiredConfirmations(blockchainConfig != null
                            ? blockchainConfig.getRequiredConfirmations()
                            : 0)
                    .build());
        }
        result.sort(Comparator.comparing(AnchorData::getId,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return result;
    }

    private List<CertificateData> findCertificatesByGreenhouseId(Long greenhouseId) {
        return em.createQuery(
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.CertificateData(c.certType, c.certNo, c.validFrom, c.validTo) "
                        + "from Certificate c where c.greenhouse.id = :greenhouseId order by c.id desc",
                CertificateData.class)
                .setParameter("greenhouseId", greenhouseId)
                .getResultList();
    }

    private QcMetricData findLatestQcByBatchId(Long batchId) {
        return em.createQuery(
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.QcMetricData(q.brix, q.avgWeightKg, q.passed, q.inspectedAt) "
                        + "from QcRecord q where q.batch.id = :batchId order by q.id desc",
                QcMetricData.class)
                .setParameter("batchId", batchId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    private SnapshotData findLatestSnapshotByBatchId(Long batchId) {
        return em.createQuery(
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.SnapshotData(s.id, s.merkleRoot, s.leafCount) "
                        + "from MerkleSnapshot s where s.batch.id = :batchId order by s.id desc",
                SnapshotData.class)
                .setParameter("batchId", batchId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }
}
