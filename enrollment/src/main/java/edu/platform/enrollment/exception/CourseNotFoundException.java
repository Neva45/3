package edu.platform.enrollment.exception;

public class CourseNotFoundException extends RuntimeException {
    public CourseNotFoundException(Long courseId) {
        super("Курс с ID " + courseId + " не был найден в каталоге");
    }
}