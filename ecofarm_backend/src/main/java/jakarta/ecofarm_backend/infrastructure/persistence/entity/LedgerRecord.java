package jakarta.ecofarm_backend.infrastructure.persistence.entity;

import jakarta.ecofarm_backend.common.enums.LedgerRecordStatus;
import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "ledger_records")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class LedgerRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "event_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    @JsonIgnore
    private CultivationEvent event;

    @Column(name = "tx_hash")
    private String txHash;

    @Column(name = "block_number")
    private Long blockNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    @Setter(AccessLevel.NONE)
    private LedgerRecordStatus status;

    @Column(name = "confirmed_at")
    private Long confirmedAt;

    @Override
    public String toString() {
        return "LedgerRecord{id=" + getId() + ", txHash='" + txHash + "', status=" + status + "}";
    }
}
