package jakarta.ecofarm_backend.modules.blockchain.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReconciliationPageResponse {
    @PositiveOrZero
    Integer page;
    @Positive
    Integer size;
    Long totalElements;
    Integer totalPages;
    Long checkedAt;
    List<ReconciliationItem> content;
}