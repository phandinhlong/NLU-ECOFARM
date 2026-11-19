package jakarta.ecofarm_backend.common.dto.response;

import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
@Builder
@Getter
@NoArgsConstructor
public class SnapshotInfo {
    Long id;
    String merkleRoot;
    Integer leafCount;

    public SnapshotInfo(Long id, String merkleRoot, Integer leafCount) {
        this.id = id;
        this.merkleRoot = merkleRoot;
        this.leafCount = leafCount;
    }
}