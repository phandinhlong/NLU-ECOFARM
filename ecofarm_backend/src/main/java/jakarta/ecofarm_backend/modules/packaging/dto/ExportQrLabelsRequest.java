package jakarta.ecofarm_backend.modules.packaging.dto;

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
public class ExportQrLabelsRequest {

    private boolean reprint;

    private Integer fromSerial;

    private Integer toSerial;

    private String format;
}
