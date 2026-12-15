package studio.quedena.gqgate.starter.security;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Writes 401/403 ProblemDetail bodies for the GQ Gate chain without secrets. */
final class GQGateProblemWriter {
    private GQGateProblemWriter() {
    }

    static void write(HttpServletResponse response, int status, String title, String detail) throws IOException {
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"" + title + "\",\"status\":" + status
                + ",\"detail\":\"" + detail + "\"}");
    }

    static void unauthorized(HttpServletResponse response) throws IOException {
        write(response, 401, "Unauthorized", "Missing or invalid integration credential");
    }

    static void forbidden(HttpServletResponse response) throws IOException {
        write(response, 403, "Forbidden", "The integration credential cannot use this capability");
    }
}
