package jakarta.ecofarm_backend.common.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tham số xuất tem QR (in lần đầu hoặc in lại) theo khoảng serial và định dạng tệp.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportQrLabelsRequest {

    private boolean reprint;

    private Integer fromSerial;

    private Integer toSerial;

    private String format;
}
