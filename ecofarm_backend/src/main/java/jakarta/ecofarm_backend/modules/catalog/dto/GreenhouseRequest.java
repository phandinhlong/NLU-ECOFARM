package jakarta.ecofarm_backend.modules.catalog.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.math.BigDecimal;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@ToString
public class GreenhouseRequest {
    @NotBlank(message = "Greenhouse name must not be blank")
    @Size(max = 255, message = "Greenhouse name must be at most 255 characters")
    private String name;

    @Size(max = 500, message = "Location must be at most 500 characters")
    private String location;

    @DecimalMin(value = "0", message = "Diện tích phải lớn hơn hoặc bằng 0")
    @Digits(integer = 8, fraction = 2, message = "Diện tích tối đa 8 chữ số nguyên và 2 chữ số thập phân")
    private BigDecimal areaSqm;

    @Pattern(regexp = "ACTIVE|INACTIVE|MAINTENANCE", message = "Trạng thái phải là ACTIVE, INACTIVE hoặc MAINTENANCE")
    private String status;

    private Boolean active;

    @PositiveOrZero
    private Long version;
}
