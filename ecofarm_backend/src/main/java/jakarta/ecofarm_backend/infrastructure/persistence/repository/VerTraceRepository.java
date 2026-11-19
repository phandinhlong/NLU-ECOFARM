package jakarta.ecofarm_backend.infrastructure.persistence.repository;

/**
 * Tải toàn bộ dữ liệu cần thiết để tra cứu công khai một mã QR.
 * Implement: {@code impl.VerTraceRepositoryImpl}.
 */
public interface VerTraceRepository {
    TraceData load(String code);
}
