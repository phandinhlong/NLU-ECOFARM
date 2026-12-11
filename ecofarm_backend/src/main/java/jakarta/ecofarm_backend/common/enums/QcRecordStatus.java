package jakarta.ecofarm_backend.common.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public enum QcRecordStatus {
    PENDING_REVIEW,
    QC_PASSED,
    REJECTED,
    FAILED,
    SUPERSEDED;

    private static final Map<QcRecordStatus, Map<QcEvent, QcRecordStatus>> TRANSITIONS;

    static {
        Map<QcRecordStatus, Map<QcEvent, QcRecordStatus>> map = new EnumMap<>(QcRecordStatus.class);
        map.put(PENDING_REVIEW, transitions(
                QcEvent.APPROVE, QC_PASSED,
                QcEvent.REJECT, REJECTED));
        map.put(QC_PASSED, transitions());
        map.put(REJECTED, transitions());
        map.put(FAILED, transitions());
        map.put(SUPERSEDED, transitions());
        TRANSITIONS = Collections.unmodifiableMap(map);
    }

    private static Map<QcEvent, QcRecordStatus> transitions(Object... pairs) {
        Map<QcEvent, QcRecordStatus> map = new EnumMap<>(QcEvent.class);
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((QcEvent) pairs[i], (QcRecordStatus) pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    public QcRecordStatus fire(QcEvent event) {
        QcRecordStatus target = TRANSITIONS.get(this).get(event);
        if (target == null) {
            throw new IllegalStateException("Invalid transition from " + this + " with event " + event);
        }
        return target;
    }

    public boolean canFire(QcEvent event) {
        return TRANSITIONS.get(this).containsKey(event);
    }
}
