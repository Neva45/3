package edu.platform.catalog;

import edu.platform.catalog.dto.CourseOffer;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.time.Duration;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

    // Имитация базы данных. Для варианта 5 назовем курсы, связанные с тестами.
    private final Map<Long, CourseOffer> mockDatabase = Map.of(
        1L, new CourseOffer(1L, "Java Basics Quiz", 5000),
        2L, new CourseOffer(2L, "Spring Boot Testing", 7000),
        3L, new CourseOffer(3L, "Reactive WebFlux", 6000)
    );

    @GetMapping("/{id}/offer")
    public Mono<CourseOffer> getCourseOffer(
            @PathVariable Long id, 
            @RequestParam(required = false) Long delay) { // <-- Добавили параметр
        
        CourseOffer offer = mockDatabase.get(id);
        if (offer == null) {
            return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));
        }
        
        // Если передан параметр delay, задерживаем ответ
        if (delay != null && delay > 0) {
            return Mono.delay(Duration.ofMillis(delay)).map(tick -> offer);
        }
        
        return Mono.just(offer);
    }

    @GetMapping("/{id}/slow-offer")
    public Mono<CourseOffer> getSlowOffer(@PathVariable Long id) {
        // Искусственная задержка 5 секунд
        return Mono.delay(java.time.Duration.ofSeconds(5))
                   .map(tick -> mockDatabase.get(id));
    }
}