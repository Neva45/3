package edu.platform.enrollment.dto;

public record CourseOffer(
    Long courseId,
    String title,
    Integer price
) {}