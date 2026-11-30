package jakarta.ecofarm_backend.modules.acttachment.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.ws.rs.FormParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import org.jboss.resteasy.plugins.providers.multipart.InputPart;

import java.math.BigDecimal;

@Getter
@ToString
@AllArgsConstructor
@NoArgsConstructor
public class CreateEventAttachmentRequest {

    @FormParam("eventId")
    @NotNull(message = "eventId is required")
    @Positive(message = "eventId must be positive")
    private Long eventId;

    @FormParam("capturedAt")
    private Long capturedAt;

    @FormParam("gpsLat")
    @DecimalMin(value = "-90.0000000", message = "gpsLat must be between -90 and 90")
    @DecimalMax(value = "90.0000000",  message = "gpsLat must be between -90 and 90")
    private BigDecimal gpsLat;

    @FormParam("gpsLng")
    @DecimalMin(value = "-180.0000000", message = "gpsLng must be between -180 and 180")
    @DecimalMax(value = "180.0000000",  message = "gpsLng must be between -180 and 180")
    private BigDecimal gpsLng;

    @FormParam("gpsAccuracyM")
    private Double gpsAccuracyM;

    @FormParam("file")
    private InputPart file;
}
