package jakarta.ecofarm_backend.common.dto.request;

import jakarta.ecofarm_backend.common.enums.EventReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventPageCriteria {

    private Long batchId;
    private Long lastIndex;
    private EventReviewStatus reviewStatus;
    /** Loại sự kiện do chính người đang xem ghi (không thể tự duyệt). */
    private Long excludeRecordedById;
    private int limit;
}
