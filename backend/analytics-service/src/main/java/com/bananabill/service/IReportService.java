package com.bananabill.service;

import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface IReportService {
    Map<String, Object> getMonthlyReport(int year, int month, Pageable pageable);

    List<Map<String, Object>> getAvailableMonths();

    Map<String, Object> getDateRangeReport(LocalDate startDate, LocalDate endDate, Pageable pageable);

    /** Evicts the current month's cache entry. Called on bill.created events. */
    void invalidateCurrentMonthCache();
}
