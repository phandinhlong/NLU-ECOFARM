package jakarta.ecofarm_backend.common.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class RecallRequest {
    @NotBlank(message = "Lý do thu hồi là bắt buộc")
    private String reason;

    public RecallRequest() {}

    public RecallRequest(String reason) {
        this.reason = reason;
    }

}
