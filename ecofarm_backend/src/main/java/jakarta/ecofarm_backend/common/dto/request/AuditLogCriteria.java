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
public class AuditLogCriteria extends BaseCriteria {

    @QueryParam("actorId")
    private Long actorId;

    @QueryParam("action")
    private String action;

    @QueryParam("entity")
    private String entity;

    @QueryParam("from")
    private Long from;

    @QueryParam("to")
    private Long to;

    @QueryParam("keyword")
    private String keyword;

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

    public Optional<String> getActionFilter() {
        return Optional.ofNullable(action).filter(v -> !v.isBlank());
    }

    public Optional<String> getEntityFilter() {
        return Optional.ofNullable(entity).filter(v -> !v.isBlank());
    }

    public Optional<String> getKeywordFilter() {
        return Optional.ofNullable(keyword).filter(v -> !v.isBlank()).map(String::trim);
    }

    public Optional<Long> getFromFilter() {
        return Optional.ofNullable(from).filter(v -> v > 0);
    }

    public Optional<Long> getToFilter() {
        return Optional.ofNullable(to).filter(v -> v > 0);
    }
}
