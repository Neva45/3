package edu.platform.enrollment;

import edu.platform.enrollment.dto.CourseOffer;
import edu.platform.enrollment.dto.EnrollmentOffer;
import edu.platform.enrollment.exception.CatalogUnavailableException;
import edu.platform.enrollment.exception.CourseNotFoundException;
import edu.platform.enrollment.dto.QuizInfo;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/enrollment-offers")
public class EnrollmentOfferController {

    private final WebClient catalogWebClient;
    private final MeterRegistry meterRegistry; // Внедряем метрики

    public EnrollmentOfferController(WebClient catalogWebClient, MeterRegistry meterRegistry) {
        this.catalogWebClient = catalogWebClient;
        this.meterRegistry = meterRegistry;
    }

    @GetMapping
    public Mono<EnrollmentOffer> getEnrollmentOffer(
            @RequestParam Long courseId,
            @RequestParam(required = false) Long delay) { // <-- Добавили параметр

        return catalogWebClient.get()
                // Используем uriBuilder, чтобы передать необязательный параметр в catalog
                .uri(uriBuilder -> {
                    var builder = uriBuilder.path("/api/courses/{id}/offer");
                    if (delay != null) builder.queryParam("delay", delay);
                    return builder.build(courseId);
                })
                .retrieve()
                .bodyToMono(CourseOffer.class)
                .onErrorMap(WebClientResponseException.class, ex -> {
                    if (ex.getStatusCode().value() == 404) {
                        return new CourseNotFoundException(courseId);
                    }
                    return ex;
                })
                .onErrorMap(WebClientRequestException.class, 
                    ex -> new CatalogUnavailableException("Catalog service is currently unavailable"))
                .map(offer -> new EnrollmentOffer(
                        offer.courseId(),
                        offer.title(),
                        offer.price()
                ))
                // --- МЕТРИКИ ---
                // Фиксируем успешный запрос
                .doOnSuccess(offer -> meterRegistry.counter("enrollment_requests_total", 
                        "operation", "get_enrollment_offer", 
                        "result", "success").increment())
                // Фиксируем ошибку (404, 503, 500 - неважно, главное что это ошибка)
                .doOnError(error -> meterRegistry.counter("enrollment_requests_total", 
                        "operation", "get_enrollment_offer", 
                        "result", "error").increment());
    }

        // Добавьте этот метод в EnrollmentOfferController
    @GetMapping("/quiz") // <-- Должно быть именно так
    public Mono<QuizInfo> getQuizInfo(@RequestParam Long courseId) {
        return catalogWebClient.get()
                .uri("/api/courses/{id}/quiz", courseId)
                .retrieve()
                .bodyToMono(QuizInfo.class)
                .onErrorMap(WebClientResponseException.NotFound.class, 
                    ex -> new CourseNotFoundException(courseId))
                .onErrorMap(WebClientRequestException.class, 
                    ex -> new CatalogUnavailableException("Catalog service is unavailable"));
    }
}