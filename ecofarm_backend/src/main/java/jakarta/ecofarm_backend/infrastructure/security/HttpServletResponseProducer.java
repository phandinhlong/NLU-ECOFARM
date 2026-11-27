package jakarta.ecofarm_backend.infrastructure.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Cung cấp {@link HttpServletResponse} như một bean {@code @RequestScoped} để thoả mãn
 * {@code @Inject HttpServletResponse} trên WildFly (xem {@link HttpServletResponseCaptureFilter}).
 *
 * <p>Bean là {@code @RequestScoped} nên khi được inject vào bean {@code @ApplicationScoped},
 * CDI đưa vào một client proxy và giá trị luôn là response của request đang xử lý.
 */
@ApplicationScoped
public class HttpServletResponseProducer {

    @Produces
    @RequestScoped
    public HttpServletResponse produceHttpServletResponse() {
        return HttpServletResponseCaptureFilter.current();
    }
}
