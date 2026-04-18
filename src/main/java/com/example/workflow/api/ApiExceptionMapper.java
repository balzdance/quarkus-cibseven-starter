package com.example.workflow.api;

import com.example.workflow.api.dto.ErrorResponse;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import org.cibseven.bpm.engine.ProcessEngineException;
import org.jboss.logging.Logger;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class);

    @Override
    public Response toResponse(RuntimeException exception) {
        if (exception instanceof BadRequestException) {
            return error(Response.Status.BAD_REQUEST, exception.getMessage());
        }
        if (exception instanceof NotFoundException) {
            return error(Response.Status.NOT_FOUND, exception.getMessage());
        }
        if (exception instanceof ProcessEngineException) {
            LOG.error("Process engine error", exception);
            return error(Response.Status.INTERNAL_SERVER_ERROR, "Process engine error.");
        }

        LOG.error("Unhandled API error", exception);
        return error(Response.Status.INTERNAL_SERVER_ERROR, "Internal server error.");
    }

    private Response error(Response.Status status, String message) {
        ErrorResponse body = new ErrorResponse(status.getStatusCode(), status.getReasonPhrase(), message);
        return Response.status(status).entity(body).build();
    }
}
