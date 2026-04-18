package io.sentinel.sre.api.common;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class ProblemDetailsExceptionMapper implements ExceptionMapper<Throwable> {

    @Context
    UriInfo uriInfo;

    @Override
    public Response toResponse(Throwable exception) {
        int status = Response.Status.INTERNAL_SERVER_ERROR.getStatusCode();
        String type = "urn:sentinel:error:internal";
        String title = "Internal server error";
        String detail = exception.getMessage() == null ? "Unexpected failure" : exception.getMessage();

        if (exception instanceof WebApplicationException webApplicationException) {
            status = webApplicationException.getResponse().getStatus();
            if (status == 404) {
                type = "urn:sentinel:error:not-found";
                title = "Service not found";
            } else {
                type = "urn:sentinel:error:http-" + status;
                title = "HTTP error";
            }
        }

        ProblemDetails body = new ProblemDetails(
                type,
                title,
                status,
                detail,
                uriInfo == null ? "" : uriInfo.getPath()
        );
        return Response.status(status).entity(body).build();
    }
}
