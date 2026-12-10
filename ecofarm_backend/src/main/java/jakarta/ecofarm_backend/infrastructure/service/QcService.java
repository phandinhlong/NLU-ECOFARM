package jakarta.ecofarm_backend.infrastructure.service;

import jakarta.ecofarm_backend.infrastructure.persistence.entity.QcRecord;

public interface QcService {

    QcResult recordQc(QcRecordCommand command);

    QcResult reviewQc(QcReviewCommand command);

    QcRecord getLatestQc(Long batchId);

    HarvestResult harvestBatch(HarvestCommand command);
}
