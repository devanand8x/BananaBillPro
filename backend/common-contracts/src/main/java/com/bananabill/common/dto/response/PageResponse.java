package com.bananabill.common.dto.response;

import java.util.List;

/**
 * Paginated response wrapper — infrastructure-free DTO.
 *
 * <p>No Spring Data dependency. To build from Spring Data's {@code Page<T>},
 * use {@code PageResponseMapper.from(page)} in the {@code common} module.
 *
 * @param <T> The type of items in the list
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    /**
     * Create from raw fields (use when you have Spring Data Page values extracted)
     */
    public static <T> PageResponse<T> of(
            List<T> content,
            int pageNumber,
            int pageSize,
            long total,
            int totalPages,
            boolean first,
            boolean last) {
        return new PageResponse<>(content, pageNumber, pageSize, total, totalPages, first, last);
    }

    /**
     * Create simple list response (non-paginated, single page)
     */
    public static <T> PageResponse<T> of(List<T> items) {
        return new PageResponse<>(
                items,
                0,
                items.size(),
                items.size(),
                1,
                true,
                true);
    }
}
