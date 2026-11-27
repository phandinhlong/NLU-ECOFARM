package jakarta.ecofarm_backend.infrastructure.security;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * Giữ lại {@link HttpServletResponse} của request hiện tại để CDI có thể inject.
 *
 * <p>Weld trên WildFly chỉ cung cấp implicit bean cho {@code HttpServletRequest}, không có
 * {@code HttpServletResponse}. Vì vậy {@code @Inject HttpServletResponse} làm hỏng cả
 * deployment với lỗi {@code WELD-001408 Unsatisfied dependencies for type HttpServletResponse}.
 * Filter này capture response theo thread của request, {@link HttpServletResponseProducer}
 * biến nó thành bean {@code @RequestScoped} nên các injection point sẵn có (AuthFacadeImpl)
 * hoạt động lại mà không phải sửa code nghiệp vụ.
 */
@WebFilter("/*")
public class HttpServletResponseCaptureFilter implements Filter {

    private static final ThreadLocal<HttpServletResponse> CURRENT = new ThreadLocal<>();

    static HttpServletResponse current() {
        return CURRENT.get();
    }

    @Override
    public void init(FilterConfig filterConfig) {
        // no-op
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        CURRENT.set((HttpServletResponse) response);
        try {
            chain.doFilter(request, response);
        } finally {
            CURRENT.remove();
        }
    }

    @Override
    public void destroy() {
        // no-op
    }
}
