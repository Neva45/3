package edu.platform.catalog.dto;

public record CourseOffer(
    Long courseId,
    String title,
    Integer price
) {}