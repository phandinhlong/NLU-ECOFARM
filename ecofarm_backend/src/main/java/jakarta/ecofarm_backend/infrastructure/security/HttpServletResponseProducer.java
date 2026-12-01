package jakarta.ecofarm_backend.infrastructure.security;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.servlet.http.HttpServletResponse;

@ApplicationScoped
public class HttpServletResponseProducer {

    @Produces
    @RequestScoped
    public HttpServletResponse produceHttpServletResponse() {
        return HttpServletResponseCaptureFilter.current();
    }
}
