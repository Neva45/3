package edu.platform.enrollment.dto;

public record EnrollmentOffer(
    Long courseId,
    String title,
    Integer price
) {}