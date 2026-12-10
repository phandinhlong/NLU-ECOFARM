package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.AnchorEvent;
import jakarta.ecofarm_backend.common.enums.AnchorStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "anchors")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class Anchor extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "snapshot_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private MerkleSnapshot snapshot;

    @Column(name = "chain_id")
    @Positive
    private Integer chainId;

    @Column(name = "contract_address")
    private String contractAddress;

    @Column(name = "tx_hash")
    private String txHash;

    @Column(name = "block_number")
    @Positive
    private Long blockNumber;

    @Column(name = "confirmations")
    @PositiveOrZero
    private int confirmations;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(lombok.AccessLevel.NONE)
    private AnchorStatus status;

    @Column(name = "anchored_at")
    private Long anchoredAt;

    @Column(name = "explorer_url")
    private String explorerUrl;

    public AnchorStatus fire(AnchorEvent event) {
        if (status == null) {
            throw new IllegalStateException("Cannot fire event on null status");
        }
        return status.fire(event);
    }

    public boolean canFire(AnchorEvent event) {
        if (status == null) {
            return false;
        }
        return status.canFire(event);
    }

    public void applyStatus(AnchorStatus next) {
        this.status = next;
    }

    @Override
    public String toString() {
        return "Anchor{id=" + getId() + ", chainId=" + chainId + ", status=" + status + "}";
    }
}
