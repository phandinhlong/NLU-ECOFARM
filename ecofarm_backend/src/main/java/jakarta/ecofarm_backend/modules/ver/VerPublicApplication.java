package jakarta.ecofarm_backend.modules.ver;

import jakarta.ecofarm_backend.infrastructure.cors.CorsFilter;
import jakarta.ecofarm_backend.modules.ver.filter.RateLimitFilter;
import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import java.util.Set;

@ApplicationPath("/public")
public class VerPublicApplication extends Application {

    @Override
    public Set<Class<?>> getClasses() {
        return Set.of(
                PublicTraceResource.class,
                QrKeyResource.class,
                RateLimitFilter.class,
                CorsFilter.class);
    }
}
