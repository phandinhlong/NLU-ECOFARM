package jakarta.ecofarm_backend.infrastructure.persistence.repository;

public interface VerTraceRepository {
    TraceData load(String code);
}
