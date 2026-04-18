package com.example.workflow.service;

import com.example.workflow.api.dto.ProcessStartRequest;
import com.example.workflow.api.dto.ProcessStartResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.cibseven.bpm.engine.RuntimeService;
import org.cibseven.bpm.engine.runtime.ProcessInstance;
import org.jboss.logging.Logger;

@ApplicationScoped
public class ProcessStartService {

    public static final String PROCESS_DEFINITION_KEY = "demo-process";

    private static final Logger LOG = Logger.getLogger(ProcessStartService.class);

    @Inject
    RuntimeService runtimeService;

    @Inject
    ObjectMapper objectMapper;

    @Inject
    SecurityIdentity securityIdentity;

    @Transactional
    public ProcessStartResponse startProcess(ProcessStartRequest request) {
        validate(request);

        String requestReference = firstNonBlank(request.requestReference(), UUID.randomUUID().toString());
        String businessKey = firstNonBlank(request.businessKey(), requestReference);
        String payloadJson = writePayload(request);

        Map<String, Object> variables = new HashMap<>();
        variables.put("requestReference", requestReference);
        variables.put("businessKey", businessKey);
        variables.put("payloadJson", payloadJson);
        variables.put("submittedAt", OffsetDateTime.now().toString());
        variables.put("submittedBy", securityIdentity.getPrincipal().getName());

        ProcessInstance processInstance = runtimeService
                .createProcessInstanceByKey(PROCESS_DEFINITION_KEY)
                .businessKey(businessKey)
                .setVariables(variables)
                .execute();

        LOG.infov(
                "Started process instance {0} for definition {1}, businessKey={2}, requestReference={3}",
                processInstance.getProcessInstanceId(),
                PROCESS_DEFINITION_KEY,
                businessKey,
                requestReference
        );

        return new ProcessStartResponse(
                processInstance.getProcessInstanceId(),
                PROCESS_DEFINITION_KEY,
                businessKey,
                requestReference,
                "ACCEPTED"
        );
    }

    private void validate(ProcessStartRequest request) {
        if (request == null) {
            throw new BadRequestException("Request body is required.");
        }
        if (request.payload() == null || request.payload().isNull()) {
            throw new BadRequestException("Field 'payload' is required.");
        }
        if (!request.payload().isObject()) {
            throw new BadRequestException("Field 'payload' must be a JSON object.");
        }
    }

    private String writePayload(ProcessStartRequest request) {
        try {
            return objectMapper.writeValueAsString(request.payload());
        } catch (JsonProcessingException e) {
            throw new BadRequestException("Payload cannot be serialized as JSON.", e);
        }
    }

    private String firstNonBlank(String candidate, String fallback) {
        if (candidate == null || candidate.isBlank()) {
            return fallback;
        }
        return candidate;
    }
}
