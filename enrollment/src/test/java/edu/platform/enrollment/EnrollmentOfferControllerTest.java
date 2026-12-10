package edu.platform.enrollment;

import edu.platform.enrollment.dto.CourseOffer;
import edu.platform.enrollment.dto.EnrollmentOffer;
import edu.platform.enrollment.exception.CourseNotFoundException;
import edu.platform.enrollment.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

// @WebFluxTest загружает только контроллеры WebFlux, не поднимая всю базу и конфигурацию
@WebFluxTest(controllers = EnrollmentOfferController.class)
@AutoConfigureMetrics
@Import(GlobalExceptionHandler.class) // Подключаем наш обработчик ошибок
class EnrollmentOfferControllerTest {

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private EnrollmentOfferController controller;

    // Создаем "заглушку" для WebClient
    @MockitoBean
    private WebClient catalogWebClient;

    // Вспомогательные моки для цепочки WebClient
    private WebClient.RequestHeadersUriSpec requestHeadersUriSpec;
    private WebClient.RequestHeadersSpec requestHeadersSpec;
    private WebClient.ResponseSpec responseSpec;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        requestHeadersUriSpec = mock(WebClient.RequestHeadersUriSpec.class);
        requestHeadersSpec    = mock(WebClient.RequestHeadersSpec.class);
        responseSpec          = mock(WebClient.ResponseSpec.class);

        when(catalogWebClient.get()).thenReturn(requestHeadersUriSpec);

        // Перегрузка uri(Function<UriBuilder, URI>) — её и вызывает контроллер
        when(requestHeadersUriSpec.uri(any(java.util.function.Function.class)))
                .thenReturn(requestHeadersSpec);

        // Перегрузка uri(String, Object...) — на случай, если контроллер где-то её использует
        when(requestHeadersUriSpec.uri(anyString(), any(Object[].class)))
                .thenReturn(requestHeadersSpec);

        when(requestHeadersSpec.retrieve()).thenReturn(responseSpec);
    }

    // ==========================================
    // ТЕСТЫ WEBTESTCLIENT (Проверка HTTP-слоя)
    // ==========================================

    @Test
    void testWebClient_Success() {
        // Имитируем успешный ответ от catalog
        CourseOffer mockOffer = new CourseOffer(1L, "Test Course", 100);
        when(responseSpec.bodyToMono(CourseOffer.class)).thenReturn(Mono.just(mockOffer));

        webTestClient.get()
                .uri("/api/enrollment-offers?courseId=1")
                .exchange()
                .expectStatus().isOk() // Ожидаем 200 OK
                .expectBody()
                .jsonPath("$.courseId").isEqualTo(1)
                .jsonPath("$.title").isEqualTo("Test Course");
    }

    @Test
    void testWebClient_CourseNotFound() {
        // Имитируем ошибку 404 от catalog
        when(responseSpec.bodyToMono(CourseOffer.class))
                .thenReturn(Mono.error(new WebClientResponseException(404, "Not Found", null, null, null)));

        webTestClient.get()
                .uri("/api/enrollment-offers?courseId=999")
                .exchange()
                .expectStatus().isNotFound() // Ожидаем 404 Not Found
                .expectBody()
                .jsonPath("$.code").isEqualTo("COURSE_NOT_FOUND");
    }

    @Test
    void testWebClient_CatalogStopped() {
        // Имитируем сетевую ошибку (catalog недоступен)
        when(responseSpec.bodyToMono(CourseOffer.class))
                .thenReturn(Mono.error(mock(WebClientRequestException.class)));

        webTestClient.get()
                .uri("/api/enrollment-offers?courseId=1")
                .exchange()
                .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE) // Ожидаем 503
                .expectBody()
                .jsonPath("$.code").isEqualTo("CATALOG_UNAVAILABLE");
    }

    // ==========================================
    // ТЕСТЫ STEPVERIFIER (Проверка реактивных цепочек)
    // ==========================================

    @Test
    void testStepVerifier_Success_Data() {
        CourseOffer mockOffer = new CourseOffer(1L, "Test Course", 100);
        when(responseSpec.bodyToMono(CourseOffer.class)).thenReturn(Mono.just(mockOffer));

        // Получаем Mono напрямую из контроллера
        Mono<EnrollmentOffer> result = controller.getEnrollmentOffer(1L,null);

        StepVerifier.create(result)
                .expectNextMatches(offer -> offer.courseId().equals(1L) && offer.title().equals("Test Course"))
                .verifyComplete(); // Ожидаем, что поток успешно завершится
    }

    @Test
    void testStepVerifier_Success_EmptyResult() {
        // Пустой ответ (имитация того, что catalog вернул пустоту, хотя в реальности он вернет 404)
        when(responseSpec.bodyToMono(CourseOffer.class)).thenReturn(Mono.empty());

        Mono<EnrollmentOffer> result = controller.getEnrollmentOffer(1L,null);

        StepVerifier.create(result)
                .verifyComplete(); // Ожидаем, что поток просто закроется без данных
    }

    @Test
    void testStepVerifier_Error() {
        // Имитируем ошибку 404
        when(responseSpec.bodyToMono(CourseOffer.class))
                .thenReturn(Mono.error(new WebClientResponseException(404, "Not Found", null, null, null)));

        Mono<EnrollmentOffer> result = controller.getEnrollmentOffer(999L, null);

        StepVerifier.create(result)
                .expectError(CourseNotFoundException.class) // Ожидаем наше кастомное исключение
                .verify();
    }
}