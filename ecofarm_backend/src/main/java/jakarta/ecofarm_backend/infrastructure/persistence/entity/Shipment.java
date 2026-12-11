package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.ShipmentEvent;
import jakarta.ecofarm_backend.common.enums.ShipmentStatus;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "shipments")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class Shipment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "batch_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private Batch batch;

    @Column(name = "destination", nullable = false)
    private String destination;

    @Column(name = "vehicle_plate", nullable = false, length = 20)
    private String vehiclePlate;

    @Column(name = "shipped_at")
    private Long shippedAt;

    @Column(name = "received_at")
    private Long receivedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(AccessLevel.NONE)
    private ShipmentStatus status;

    @Column(name = "note", columnDefinition = "TEXT")
    private String note;

    public ShipmentStatus fire(ShipmentEvent event) {
        if (status == null) {
            throw new IllegalStateException("Cannot fire event " + event + " on null status");
        }
        ShipmentStatus target = status.fire(event);
        this.status = target;
        return target;
    }

    public boolean canFire(ShipmentEvent event) {
        return status != null && status.canFire(event);
    }

    public void applyStatus(ShipmentStatus next) {
        this.status = next;
    }

    @Override
    public String toString() {
        return "Shipment{id=" + getId() + ", destination='" + destination + "', status=" + status + "}";
    }
}
