package studio.quedena.gqgate.starter.console;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import studio.quedena.gqgate.starter.model.GQGateConflictException;
import studio.quedena.gqgate.starter.model.GQGateNotFoundException;
import studio.quedena.gqgate.starter.model.GQGateRejectedException;
import studio.quedena.gqgate.starter.roles.GQGateRolesController;

import java.util.Map;

/** Maps console errors to ProblemDetail without internal details. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(assignableTypes = {GQGateConsoleController.class, GQGateCapabilitiesController.class,
        GQGateRolesController.class})
public class GQGateConsoleControllerAdvice {
    private static final Logger log = LoggerFactory.getLogger(GQGateConsoleControllerAdvice.class);

    @ExceptionHandler(GQGateConsoleService.InvalidRequestException.class)
    public ProblemDetail invalid(GQGateConsoleService.InvalidRequestException ex) {
        return withErrors(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage()), ex.getFieldErrors());
    }

    @ExceptionHandler(GQGateRejectedException.class)
    public ProblemDetail rejected(GQGateRejectedException ex) {
        return withErrors(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage()), ex.getFieldErrors());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class})
    public ProblemDetail malformed(Exception ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    @ExceptionHandler(GQGateNotFoundException.class)
    public ProblemDetail notFound(GQGateNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(GQGateConflictException.class)
    public ProblemDetail conflict(GQGateConflictException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception ex) {
        log.error("GQ Gate console request failed", ex);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }

    private static ProblemDetail withErrors(ProblemDetail problem, Map<String, String> errors) {
        if (!errors.isEmpty()) {
            problem.setProperty("errors", errors);
        }
        return problem;
    }
}
