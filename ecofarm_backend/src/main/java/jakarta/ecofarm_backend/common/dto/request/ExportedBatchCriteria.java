package jakarta.ecofarm_backend.common.dto.request;

import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.util.Optional;

/**
 * Bộ lọc cho danh sách lô đã xuất ra thị trường (đã kích hoạt và xuất tem QR).
 */
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(callSuper = true)
public class ExportedBatchCriteria extends BaseCriteria {

    @QueryParam("batchCode")
    private String batchCode;

    @QueryParam("lastIndex")
    @Positive
    private Long lastIndex;

    public Optional<String> getBatchCodeFilter() {
        return Optional.ofNullable(batchCode).filter(value -> !value.isBlank());
    }

    public Optional<Long> getLastIndexFilter() {
        return Optional.ofNullable(lastIndex).filter(value -> value > 0);
    }
}
