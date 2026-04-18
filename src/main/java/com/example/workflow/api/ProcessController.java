package com.example.workflow.api;

import com.example.workflow.api.dto.ProcessStartRequest;
import com.example.workflow.api.dto.ProcessStartResponse;
import com.example.workflow.service.ProcessStartService;
import io.quarkus.security.Authenticated;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/api/process")
@Authenticated
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class ProcessController {

    @Inject
    ProcessStartService processStartService;

    @POST
    @Path("/start")
    public Response start(ProcessStartRequest request) {
        ProcessStartResponse response = processStartService.startProcess(request);
        return Response.accepted(response).build();
    }
}
