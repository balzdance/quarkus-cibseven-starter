package com.example.workflow.api.dto;

public record ErrorResponse(
        int status,
        String error,
        String message
) {
}
