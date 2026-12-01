package jakarta.ecofarm_backend.common.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipmentStatusTest {

    @Test
    void pendingCanDispatchOrCancel() {
        assertTrue(ShipmentStatus.PENDING.canFire(ShipmentEvent.DISPATCH));
        assertTrue(ShipmentStatus.PENDING.canFire(ShipmentEvent.CANCEL));
        assertEquals(ShipmentStatus.SHIPPED, ShipmentStatus.PENDING.fire(ShipmentEvent.DISPATCH));
    }

    @Test
    void shippedCanReceiveOrCancelButNotDispatchAgain() {
        assertTrue(ShipmentStatus.SHIPPED.canFire(ShipmentEvent.RECEIVE));
        assertFalse(ShipmentStatus.SHIPPED.canFire(ShipmentEvent.DISPATCH));
        assertEquals(ShipmentStatus.DELIVERED, ShipmentStatus.SHIPPED.fire(ShipmentEvent.RECEIVE));
    }

    @Test
    void terminalStatesRejectEveryEvent() {
        for (ShipmentStatus status : new ShipmentStatus[]{ShipmentStatus.DELIVERED, ShipmentStatus.CANCELLED}) {
            for (ShipmentEvent event : ShipmentEvent.values()) {
                assertFalse(status.canFire(event), status + " should not accept " + event);
            }
        }
        assertThrows(IllegalStateException.class,
                () -> ShipmentStatus.DELIVERED.fire(ShipmentEvent.CANCEL));
    }

    @Test
    void fromStringFallsBackToPendingForUnknownValues() {
        assertEquals(ShipmentStatus.SHIPPED, ShipmentStatus.fromString("shipped"));
        assertEquals(ShipmentStatus.PENDING, ShipmentStatus.fromString(null));
        assertEquals(ShipmentStatus.PENDING, ShipmentStatus.fromString("???"));
    }
}
