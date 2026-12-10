package jakarta.ecofarm_backend.infrastructure.service;

import java.util.List;

public interface ReconciliationService {
    List<ReconciliationView> reconcileAll();
}
