package jakarta.ecofarm_backend.common.dto.response;

import lombok.*;

@Builder
@Getter
@NoArgsConstructor
public class AuditError {
    String message;
    String batchIdHash;
    int seq;

    public AuditError(String message, String batchIdHash, int seq) {
        this.message = message;
        this.batchIdHash = batchIdHash;
        this.seq = seq;
    }

    @Override
    public String toString() {
        return "AuditError{message='" + message + "', batchIdHash='" + batchIdHash + "', seq=" + seq + "}";
    }
}
