package com.example.workflow.api.dto;

public record ProcessStartResponse(
        String processInstanceId,
        String processDefinitionKey,
        String businessKey,
        String requestReference,
        String status
) {
}
