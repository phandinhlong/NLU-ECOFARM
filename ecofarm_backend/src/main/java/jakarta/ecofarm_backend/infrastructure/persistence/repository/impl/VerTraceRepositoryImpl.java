package jakarta.ecofarm_backend.infrastructure.persistence.repository.impl;

import jakarta.ecofarm_backend.common.util.BlockchainChainUtil;
import jakarta.ecofarm_backend.common.util.CanonicalJsonUtil;
import jakarta.ecofarm_backend.config.BlockchainConfig;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Anchor;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Greenhouse;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.PackageEntity;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.QrCode;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Recall;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Variety;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.AnchorRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.BatchRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CertificateData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QcMetricData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.QrCodeRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.RecallData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.RecallRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.SnapshotData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.TraceEventData;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.VerTraceRepository;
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
    private BlockchainConfig blockchainConfig;

    @Inject
    private BatchRepository batchRepository;

    @Override
    public TraceData load(String code) {
        QrCode qr = qrCodeRepository.findByCode(code);
        if (qr == null) {
            Batch batch = batchRepository != null ? batchRepository.findByBatchCode(code) : null;
            if (batch == null) {
                return null;
            }
            TraceData batchData = TraceData.builder()
                    .qrCode(batch.getBatchCode())
                    .batchStatus(batch.getStatus() == null ? null : batch.getStatus().name())
                    .build();
            fillBatch(batchData, batch);
            return batchData;
        }

        TraceData data = TraceData.builder()
                .qrCode(qr.getQrCode())
                .qrStatus(qr.getStatus() == null ? null : qr.getStatus().name())
                .generatedAt(qr.getGeneratedAt())
                .activatedAt(qr.getActivatedAt())
                .build();

        PackageEntity pkg = qr.getPkg();
        if (pkg != null) {
            data.setPackageCode(pkg.getPackageCode());
            data.setWeightKg(pkg.getWeightKg());
            data.setUnitCount(pkg.getUnitCount());
            Batch batch = pkg.getBatch();
            if (batch != null) {
                data.setBatchStatus(batch.getStatus() == null ? null : batch.getStatus().name());
                fillBatch(data, batch);
            }
        }
        return data;
    }

    private void fillBatch(TraceData data, Batch batch) {
        data.setBatchId(batch.getId());
        data.setBatchCode(batch.getBatchCode());
        data.setBatchStatus(batch.getStatus() == null ? null : batch.getStatus().name());
        data.setStartDate(batch.getStartDate());
        data.setExpectedHarvestDate(batch.getExpectedHarvestDate());
        data.setActualHarvestDate(batch.getActualHarvestDate());
        data.setQuantityPlanted(batch.getQuantityPlanted());
        data.setBatchActive(batch.isActive());

        Greenhouse greenhouse = batch.getGreenhouse();
        if (greenhouse != null) {
            data.setGreenhouseId(greenhouse.getId());
            data.setGreenhouseName(greenhouse.getName());
            data.setGreenhouseLocation(greenhouse.getLocation());
            data.setCertificates(findCertificatesByGreenhouseId(greenhouse.getId()));
        }

        Variety variety = batch.getVariety();
        if (variety != null) {
            data.setVarietyName(variety.getName());
            data.setVarietyDescription(variety.getDescription());
            data.setGrowthCycleDays(variety.getGrowthCycleDays());
        }

        List<CultivationEvent> events = cultivationEventRepository.findByBatchIdOrderBySeqAsc(batch.getId());
        data.setEvents(events);
        data.setTimeline(mapTimeline(events));
        data.setMetrics(findLatestQcByBatchId(batch.getId()));

        List<Recall> recalls = recallRepository.findByBatchId(batch.getId());
        data.setRecalls(mapRecalls(recalls));
        data.setRecalled(recalls != null && !recalls.isEmpty());

        SnapshotData snapshot = findLatestSnapshotByBatchId(batch.getId());
        if (snapshot != null) {
            data.setRootHash(snapshot.getRootHash());
            data.setEventCount(snapshot.getEventCount());
            data.setSnapshotId(snapshot.getId());
            data.setSnapshotMetadata(snapshot.getMetadata());
            data.setAnchors(mapAnchors(anchorRepository.findBySnapshotId(snapshot.getId())));
        }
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
                    .eventHash(CanonicalJsonUtil.hashJson(e.getEventData()))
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
                    .recallReason(r.getRecallReason())
                    .initiatedAt(r.getInitiatedAt() != null ? r.getInitiatedAt() : r.getCreatedAt())
                    .completedAt(r.getCompletedAt())
                    .affectedQuantity(r.getAffectedQuantity())
                    .notes(r.getNotes())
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
            String txHash = a.getBlockchainTxHash();
            String explorerUrl = null;
            if (txHash != null && blockchainConfig != null) {
                explorerUrl = BlockchainChainUtil.isPublicChainName(a.getChainName(), blockchainConfig)
                        ? blockchainConfig.publicTxUrl(txHash)
                        : blockchainConfig.privateTxUrl(txHash);
            }
            result.add(AnchorData.builder()
                    .id(a.getId())
                    .snapshotId(a.getSnapshot() != null ? a.getSnapshot().getId() : null)
                    .chainName(a.getChainName())
                    .blockchainTxHash(txHash)
                    .blockNumber(a.getBlockNumber())
                    .status(a.getStatus() == null ? null : a.getStatus().name())
                    .anchoredAt(a.getAnchoredAt())
                    .explorerUrl(explorerUrl)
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
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.CertificateData(c.certificateType, c.issuer, c.issueDate, c.expiryDate, c.certificateUrl) "
                        + "from Certificate c where c.greenhouse.id = :greenhouseId order by c.id desc",
                CertificateData.class)
                .setParameter("greenhouseId", greenhouseId)
                .getResultList();
    }

    private QcMetricData findLatestQcByBatchId(Long batchId) {
        return em.createQuery(
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.QcMetricData(q.status, q.sampleSize, q.passCount, q.failCount, q.testResults, q.inspectedAt) "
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
                "select new jakarta.ecofarm_backend.infrastructure.persistence.repository.SnapshotData(s.id, s.rootHash, s.eventCount, s.snapshotAt, s.metadata) "
                        + "from MerkleSnapshot s where s.batch.id = :batchId order by s.id desc",
                SnapshotData.class)
                .setParameter("batchId", batchId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }
}
