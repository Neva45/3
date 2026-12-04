package edu.platform.enrollment.dto;

public record ErrorResponse(
    String code,
    String message
) {}