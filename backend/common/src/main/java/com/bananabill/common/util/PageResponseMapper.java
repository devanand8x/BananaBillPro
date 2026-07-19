package com.bananabill.common.util;

import com.bananabill.common.dto.response.PageResponse;
import org.springframework.data.domain.Page;

/**
 * Utility to convert Spring Data {@code Page<T>} into the infrastructure-free
 * {@link PageResponse} DTO defined in {@code common-contracts}.
 *
 * <p>Lives in {@code common} (which has the Spring Data dependency) so that
 * {@code common-contracts} stays lightweight.
 */
public final class PageResponseMapper {

    private PageResponseMapper() {}

    /**
     * Convert Spring Data Page to PageResponse DTO.
     *
     * @param page Spring Data paginated result
     * @param <T>  element type
     * @return infrastructure-free {@link PageResponse}
     */
    public static <T> PageResponse<T> from(Page<T> page) {
        return PageResponse.of(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast());
    }
}
