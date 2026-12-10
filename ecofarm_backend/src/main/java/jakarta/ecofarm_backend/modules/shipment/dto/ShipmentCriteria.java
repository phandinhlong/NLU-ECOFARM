package jakarta.ecofarm_backend.modules.shipment.dto;

import jakarta.ecofarm_backend.common.dto.request.BaseCriteria;
import jakarta.ecofarm_backend.common.enums.ShipmentStatus;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.Optional;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
public class ShipmentCriteria extends BaseCriteria {

    @QueryParam("batchId")
    @Positive
    private Long batchId;

    @QueryParam("status")
    private ShipmentStatus status;

    @QueryParam("lastIndex")
    @Positive
    private Long lastIndex;

    public Optional<Long> getBatchFilter() {
        return Optional.ofNullable(batchId);
    }

    public Optional<Long> getLastIndexFilter() {
        return Optional.ofNullable(lastIndex).filter(value -> value > 0);
    }
}
