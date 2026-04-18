package com.example.workflow.api.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record ProcessStartRequest(
        String businessKey,
        String requestReference,
        JsonNode payload
) {
}
