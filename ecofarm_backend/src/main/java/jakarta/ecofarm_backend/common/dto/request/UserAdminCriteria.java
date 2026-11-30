package jakarta.ecofarm_backend.common.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.QueryParam;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.util.Optional;

@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
public class UserAdminCriteria extends BaseCriteria {

    @QueryParam("role")
    private String role;

    @QueryParam("keyword")
    private String keyword;

    @QueryParam("active")
    private Boolean active;

    @QueryParam("page")
    @Min(0)
    private Integer page;

    @QueryParam("size")
    @Min(1)
    @Max(100)
    private Integer size;

    public int pageIndex() {
        return page == null || page < 0 ? 0 : page;
    }

    public int pageSize() {
        if (size == null || size < 1) {
            return LENGTH;
        }
        return Math.min(size, 100);
    }

    public Optional<String> getKeywordFilter() {
        return Optional.ofNullable(keyword).filter(value -> !value.isBlank()).map(String::trim);
    }

    public Optional<String> getRoleFilter() {
        return Optional.ofNullable(role).filter(value -> !value.isBlank()).map(String::toUpperCase);
    }
}
