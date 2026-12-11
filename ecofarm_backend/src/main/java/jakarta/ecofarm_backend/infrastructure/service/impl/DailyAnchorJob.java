package jakarta.ecofarm_backend.infrastructure.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.ecofarm_backend.common.enums.OutboxTarget;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.Batch;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.CultivationEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.MerkleSnapshot;
import jakarta.ecofarm_backend.infrastructure.persistence.entity.OutboxEvent;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.CultivationEventRepository;
import jakarta.ecofarm_backend.infrastructure.persistence.repository.MerkleSnapshotRepository;
import jakarta.ecofarm_backend.infrastructure.service.BatchService;
import jakarta.ecofarm_backend.infrastructure.service.CultivationEventService;
import jakarta.ecofarm_backend.infrastructure.service.MerkleBatchingService;
import jakarta.ecofarm_backend.infrastructure.service.OutboxEventService;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.inject.Inject;
import org.web3j.crypto.Hash;

import java.util.List;

@Singleton
public class DailyAnchorJob {

    @Inject
    private BatchService batchService;

    @Inject
    private MerkleBatchingService merkleBatchingService;

    @Inject
    private MerkleSnapshotRepository merkleSnapshotRepository;

    @Inject
    private OutboxEventService outboxEventService;

    @Inject
    private CultivationEventService cultivationEventService;

    @Inject
    private CultivationEventRepository cultivationEventRepository;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Schedule(second = "0", minute = "0", hour = "2", persistent = false, info = "DailyAnchorJob")
    public void execute() {
        try {
            List<Long> batchIds = cultivationEventRepository.findBatchIdsWithUnanchoredEvents();
            for (Long batchId : batchIds) {
                processBatch(batchId);
            }
        } catch (Exception e) {
            System.err.println("Error in DailyAnchorJob: " + e.getMessage());
        }
    }

    private void processBatch(Long batchId) {
        try {
            Batch batch = batchService.findById(batchId);
            if (batch == null) {
                return;
            }
            List<CultivationEvent> unanchoredEvents = cultivationEventService.findUnanchoredByBatchIdOrderBySeqAsc(batchId);
            if (unanchoredEvents.isEmpty()) {
                return;
            }
            int fromSeq = unanchoredEvents.get(0).getSeq();
            int toSeq = unanchoredEvents.get(unanchoredEvents.size() - 1).getSeq();
            String batchIdHash = Hash.sha3String(batch.getBatchCode());
            if (outboxEventService.existsPendingByBatchIdHashAndRange(batchIdHash, fromSeq, toSeq, OutboxTarget.PUBLIC)) {
                return;
            }

            long now = System.currentTimeMillis();
            MerkleBatchingService.BatchResult batchResult = merkleBatchingService.buildBatch(unanchoredEvents, batch.getBatchCode());

            List<List<String>> proofs = batchResult.proofs();
            for (int i = 0; i < unanchoredEvents.size(); i++) {
                CultivationEvent event = unanchoredEvents.get(i);
                if (i < proofs.size()) {
                    event.setMerkleProof(MAPPER.writeValueAsString(proofs.get(i)));
                }
                cultivationEventRepository.save(event);
            }

            ObjectNode metadataNode = MAPPER.createObjectNode();
            metadataNode.put("fromSeq", batchResult.fromSeq());
            metadataNode.put("toSeq", batchResult.toSeq());
            metadataNode.set("proofs", MAPPER.valueToTree(batchResult.proofs()));

            MerkleSnapshot newSnapshot = MerkleSnapshot.builder()
                    .batch(batch)
                    .rootHash(batchResult.merkleRoot())
                    .snapshotAt(now)
                    .eventCount(batchResult.count())
                    .metadata(metadataNode.toString())
                    .build();
            merkleSnapshotRepository.persist(newSnapshot);

            ObjectNode payload = MAPPER.createObjectNode();
            payload.put("batchId", batchIdHash);
            payload.put("rootHash", batchResult.merkleRoot());
            payload.put("merkleRoot", batchResult.merkleRoot());
            payload.put("fromSeq", batchResult.fromSeq());
            payload.put("toSeq", batchResult.toSeq());
            payload.put("eventCount", batchResult.count());
            if (newSnapshot.getId() != null) {
                payload.put("snapshotId", newSnapshot.getId());
            }

            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .batchIdHash(batchIdHash)
                    .seq(outboxEventService.findNextSeqByBatchIdHash(batchIdHash))
                    .targetChain(OutboxTarget.PUBLIC)
                    .payload(payload.toString())
                    .status(OutboxEvent.OutboxStatus.PENDING)
                    .retryCount(0)
                    .build();
            outboxEventService.persist(outboxEvent);
        } catch (Exception e) {
            System.err.println("Error processing batch " + batchId + ": " + e.getMessage());
        }
    }
}
