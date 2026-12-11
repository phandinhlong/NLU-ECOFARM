package jakarta.ecofarm_backend.modules.catalog.dto;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@ToString
public class VarietyRequest {
    @NotBlank(message = "Variety name must not be blank")
    @Size(max = 255, message = "Variety name must be at most 255 characters")
    private String name;

    private String description;

    @Min(value = 1, message = "Chu kỳ sinh trưởng phải lớn hơn 0")
    @Max(value = 365, message = "Chu kỳ sinh trưởng tối đa 365 ngày")
    private Integer growthCycleDays;

    private Boolean active;

    @PositiveOrZero
    private Long version;
}
