package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.BatchEvent;
import jakarta.ecofarm_backend.common.enums.BatchStatus;
import jakarta.inject.Inject;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "batches")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class Batch extends BaseEntity {

    @Column(name = "batch_code", unique = true)
    private String batchCode;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "greenhouse_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private Greenhouse greenhouse;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "variety_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private Variety variety;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(AccessLevel.NONE)
    private BatchStatus status;

    @Column(name = "publish_public")
    private boolean publishPublic;

    @Column(name = "sow_date")
    private LocalDate sowDate;

    @Column(name = "harvest_date")
    private LocalDate harvestDate;

    @Column(name = "salt_enc")
    private Long saltEnc;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "created_by",
            foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private User createdBy;

    @Column(name = "activated_at")
    private Long activatedAt;

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    List<BatchAssignment> batchAssignments=new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<CultivationEvent> cultivationEvents = new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PackageEntity> packageEntities = new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<QcRecord> qcRecords = new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Recall> recalls = new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Shipment> shipments = new ArrayList<>();

    @OneToMany(mappedBy = "batch", fetch = FetchType.LAZY)
    @Builder.Default
    private List<MerkleSnapshot> merkleSnapshots = new ArrayList<>();

    public BatchStatus fire(BatchEvent event) {
        if (status == null) {
            throw new IllegalStateException("Cannot fire event " + event + " on null status");
        }
        BatchStatus target = status.fire(event);
        this.status = target;
        return target;
    }

    public boolean canFire(BatchEvent event) {
        return status != null && status.canFire(event);
    }

    public void applyStatus(BatchStatus next) {
        this.status = next;
    }

    @Override
    public String toString() {
        return "Batch{id=" + getId() + ", batchCode='" + batchCode + "', status=" + status + "}";
    }
}
