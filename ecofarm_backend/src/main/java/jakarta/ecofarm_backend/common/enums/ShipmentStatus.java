package jakarta.ecofarm_backend.common.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Vòng đời phiếu xuất kho của một lô hàng.
 * PENDING (tạo phiếu) -> SHIPPED (đã xuất kho) -> DELIVERED (nơi nhận đã xác nhận).
 * PENDING/SHIPPED có thể chuyển sang CANCELLED.
 */
public enum ShipmentStatus {
    PENDING,
    SHIPPED,
    DELIVERED,
    CANCELLED;

    private static final Map<ShipmentStatus, Map<ShipmentEvent, ShipmentStatus>> TRANSITIONS;

    static {
        Map<ShipmentStatus, Map<ShipmentEvent, ShipmentStatus>> map = new EnumMap<>(ShipmentStatus.class);
        map.put(PENDING, transitions(ShipmentEvent.DISPATCH, SHIPPED, ShipmentEvent.CANCEL, CANCELLED));
        map.put(SHIPPED, transitions(ShipmentEvent.RECEIVE, DELIVERED, ShipmentEvent.CANCEL, CANCELLED));
        map.put(DELIVERED, transitions());
        map.put(CANCELLED, transitions());
        TRANSITIONS = Collections.unmodifiableMap(map);
    }

    private static Map<ShipmentEvent, ShipmentStatus> transitions(Object... pairs) {
        Map<ShipmentEvent, ShipmentStatus> map = new EnumMap<>(ShipmentEvent.class);
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((ShipmentEvent) pairs[i], (ShipmentStatus) pairs[i + 1]);
        }
        return Collections.unmodifiableMap(map);
    }

    public boolean canFire(ShipmentEvent event) {
        return TRANSITIONS.get(this).containsKey(event);
    }

    public ShipmentStatus fire(ShipmentEvent event) {
        ShipmentStatus target = TRANSITIONS.get(this).get(event);
        if (target == null) {
            throw new IllegalStateException("Invalid transition from " + this + " with event " + event);
        }
        return target;
    }

    public static ShipmentStatus fromString(String value) {
        if (value == null || value.isBlank()) {
            return PENDING;
        }
        try {
            return valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return PENDING;
        }
    }
}
