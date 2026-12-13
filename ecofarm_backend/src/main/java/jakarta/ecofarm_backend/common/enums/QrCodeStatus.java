package jakarta.ecofarm_backend.common.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public enum QrCodeStatus {
    GENERATED,
    PRINTED,
    SUPERSEDED;

    private static final Map<QrCodeStatus, Map<QrCodeEvent, QrCodeStatus>> TRANSITIONS;

    static {
        Map<QrCodeStatus, Map<QrCodeEvent, QrCodeStatus>> map = new EnumMap<>(QrCodeStatus.class);
        map.put(GENERATED, transitions(QrCodeEvent.PRINT, PRINTED));
        map.put(PRINTED, transitions(QrCodeEvent.SUPERSEDE, SUPERSEDED));
        map.put(SUPERSEDED, transitions());
        TRANSITIONS = Collections.unmodifiableMap(map);
    }

    private static Map<QrCodeEvent, QrCodeStatus> transitions(Object... pairs) {
        Map<QrCodeEvent, QrCodeStatus> map = new EnumMap<>(QrCodeEvent.class);
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((QrCodeEvent) pairs[i], (QrCodeStatus) pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    public QrCodeStatus fire(QrCodeEvent event) {
        QrCodeStatus target = TRANSITIONS.get(this).get(event);
        if (target == null) {
            throw new IllegalStateException("Invalid transition from " + this + " with event " + event);
        }
        return target;
    }

    public boolean canFire(QrCodeEvent event) {
        return TRANSITIONS.get(this).containsKey(event);
    }
}
