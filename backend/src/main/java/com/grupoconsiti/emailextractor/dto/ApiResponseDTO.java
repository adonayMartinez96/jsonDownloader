package com.grupoconsiti.emailextractor.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Generic API Response DTO for standardized responses.
 *
 * @param <T> Type of data being returned
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponseDTO<T> {

    /**
     * Response status (success, error, warning)
     */
    private String status;

    /**
     * Human-readable message
     */
    private String message;

    /**
     * Response data payload
     */
    private T data;

    /**
     * Total count for paginated results
     */
    private Long total;

    /**
     * Current page number
     */
    private Integer page;

    /**
     * Page size
     */
    private Integer size;

    /**
     * Timestamp of response
     */
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    /**
     * Error details (if applicable)
     */
    private String error;

    /**
     * Creates a success response with data
     */
    public static <T> ApiResponseDTO<T> success(T data) {
        return ApiResponseDTO.<T>builder()
                .status("success")
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates a success response with data and message
     */
    public static <T> ApiResponseDTO<T> success(T data, String message) {
        return ApiResponseDTO.<T>builder()
                .status("success")
                .message(message)
                .data(data)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates a paginated success response
     */
    public static <T> ApiResponseDTO<T> success(T data, Long total, Integer page, Integer size) {
        return ApiResponseDTO.<T>builder()
                .status("success")
                .data(data)
                .total(total)
                .page(page)
                .size(size)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates an error response
     */
    public static <T> ApiResponseDTO<T> error(String message, String error) {
        return ApiResponseDTO.<T>builder()
                .status("error")
                .message(message)
                .error(error)
                .timestamp(LocalDateTime.now())
                .build();
    }

    /**
     * Creates a simple error response
     */
    public static <T> ApiResponseDTO<T> error(String message) {
        return ApiResponseDTO.<T>builder()
                .status("error")
                .message(message)
                .timestamp(LocalDateTime.now())
                .build();
    }
}
