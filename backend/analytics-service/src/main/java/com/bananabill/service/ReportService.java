package com.bananabill.service;

import com.bananabill.common.model.Bill;
import com.bananabill.common.repository.BillRepository;
import com.bananabill.common.repository.MonthIndexRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.ConvertOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService implements IReportService {

	private static final Logger logger = LoggerFactory.getLogger(ReportService.class);

	private final BillRepository billRepository;
	private final MonthIndexRepository monthIndexRepository;
	private final MongoTemplate mongoTemplate;

	/**
	 * Two-tier caching strategy:
	 * - Past months: 1 hour TTL (data is immutable)
	 * - Current month: 5 minute TTL (data changes but report can be slightly stale)
	 *
	 * Caffeine's cache.get(key, loader) serializes concurrent requests for the same key.
	 * This means 100 concurrent users → only 1 MongoDB query, other 99 wait for result.
	 * This eliminates the "thundering herd" problem entirely.
	 */
	private Cache<String, Map<String, Object>> pastMonthCache;
	private Cache<String, Map<String, Object>> currentMonthCache;

	@PostConstruct
	void initCache() {
		this.pastMonthCache = Caffeine.newBuilder()
				.maximumSize(50)
				.expireAfterWrite(1, TimeUnit.HOURS)
				.recordStats()
				.build();
		this.currentMonthCache = Caffeine.newBuilder()
				.maximumSize(10)
				.expireAfterWrite(5, TimeUnit.MINUTES)
				.recordStats()
				.build();
	}

	public void evictReportCache(int year, int month) {
		String prefix = year + "-" + month + "-";
		pastMonthCache.asMap().keySet().removeIf(key -> key.startsWith(prefix));
		currentMonthCache.asMap().keySet().removeIf(key -> key.startsWith(prefix));
	}

	/**
	 * Evicts the current month's cache entries.
	 * Called by {@link com.bananabill.consumer.BillCreatedEventConsumer}
	 * when a new bill is created — ensures dashboard reflects latest data
	 * without waiting for the 5-minute TTL to expire.
	 */
	@Override
	public void invalidateCurrentMonthCache() {
		YearMonth now = YearMonth.now();
		evictReportCache(now.getYear(), now.getMonthValue());
		logger.info("Current-month report cache invalidated | month={}", now);
	}

	@Override
	public Map<String, Object> getMonthlyReport(int year, int month, Pageable pageable) {
		YearMonth yearMonth = YearMonth.of(year, month);
		LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
		LocalDateTime end = yearMonth.atEndOfMonth().atTime(LocalTime.MAX);

		boolean isCurrentMonth = YearMonth.now().equals(yearMonth);
		String cacheKey = year + "-" + month + "-" + pageable.getPageNumber() + "-" + pageable.getPageSize();

		// Both past and current months are cached — only TTL differs.
		// Caffeine's cache.get() ensures only 1 thread computes per key (thundering herd protection).
		Cache<String, Map<String, Object>> cache = isCurrentMonth ? currentMonthCache : pastMonthCache;
		Map<String, Object> report = cache.get(cacheKey, k -> {
			logger.info("Cache MISS for {}/{} page {} ({}), computing...",
					month, year, pageable.getPageNumber(), isCurrentMonth ? "current-5min" : "past-1hr");
			return generateReport(start, end, pageable);
		});

		// Add metadata (mutable copy since cached object is shared)
		report = new HashMap<>(report);
		report.put("year", year);
		report.put("month", month);
		report.put("monthName", yearMonth.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH));
		return report;
	}

	@Override
	public List<Map<String, Object>> getAvailableMonths() {
		return monthIndexRepository.findAll(Sort.by(Sort.Direction.DESC, "year", "month")).stream()
				.map(res -> {
					YearMonth ym = YearMonth.of(res.getYear(), res.getMonth());
					Map<String, Object> m = new HashMap<>();
					m.put("year", res.getYear());
					m.put("month", res.getMonth());
					m.put("label", ym.getMonth().name() + " " + res.getYear());
					return m;
				}).collect(Collectors.toList());
	}

	@Override
	public Map<String, Object> getDateRangeReport(LocalDate start, LocalDate end, Pageable pageable) {
		Map<String, Object> report = generateReport(start.atStartOfDay(), end.atTime(LocalTime.MAX), pageable);
		report.put("isDateRange", true);
		return report;
	}

	/**
	 * Core report generation — optimized with:
	 * 1. Caffeine cache for past months (instant on repeat hits)
	 * 2. Covering compound index on {createdAt, farmerId, netAmount, finalNetWeight}
	 * 3. MongoTemplate aggregation for farmer breakdown (handles nested 'farmer.name' field)
	 *
	 * Sequential queries are used intentionally — parallel CompletableFuture
	 * exhausts MongoDB connection pool under high concurrency (100 users × 3 parallel = 300 connections).
	 */
	private Map<String, Object> generateReport(LocalDateTime start, LocalDateTime end, Pageable pageable) {
		long t0 = System.currentTimeMillis();

		// Query 1: Paginated bills for UI table
		Page<Bill> billPage = billRepository.findByCreatedAtBetween(start, end, pageable);

		// Query 2: Summary stats (uses covering index, runs on DB server)
		BillRepository.RangeStatsResult rangeStats = billRepository.getRangeStats(start, end)
				.orElse(new BillRepository.RangeStatsResult());

		// Query 3: Farmer breakdown via MongoTemplate (handles nested 'farmer.name' dot notation)
		List<BillRepository.FarmerBreakdownResult> farmerBreakdown = getFarmerBreakdown(start, end);

		long totalBills = rangeStats.count != null ? rangeStats.count : 0;
		double totalAmount = rangeStats.totalAmount != null ? rangeStats.totalAmount.doubleValue() : 0;
		double totalWeight = rangeStats.totalWeight != null ? rangeStats.totalWeight.doubleValue() : 0;
		double averageAmount = rangeStats.averageAmount != null ? rangeStats.averageAmount.doubleValue() : 0;

		List<Map<String, Object>> farmers = farmerBreakdown.stream()
				.map(fb -> {
					Map<String, Object> m = new HashMap<>();
					m.put("name", fb.farmerName);
					m.put("mobile", fb.mobileNumber);
					m.put("billCount", fb.billCount != null ? fb.billCount.intValue() : 0);
					m.put("totalAmount", fb.totalAmount != null ? fb.totalAmount.doubleValue() : 0.0);
					m.put("totalWeight", fb.totalWeight != null ? fb.totalWeight.doubleValue() : 0.0);
					return m;
				})
				.collect(Collectors.toList());

		Map<String, Object> report = new HashMap<>();
		report.put("bills", billPage.getContent());
		report.put("totalPages", billPage.getTotalPages());
		report.put("totalElements", billPage.getTotalElements());
		report.put("currentPage", billPage.getNumber());
		report.put("totalBills", totalBills);
		report.put("totalAmount", totalAmount);
		report.put("totalWeight", totalWeight);
		report.put("averageAmount", averageAmount);
		report.put("farmers", farmers);

		logger.info("Report generated in {}ms ({} bills, {} farmers)",
				System.currentTimeMillis() - t0, totalBills, farmers.size());
		return report;
	}

	/**
	 * Farmer breakdown aggregation using MongoTemplate.
	 * Must use MongoTemplate because @Aggregation annotation can't handle
	 * nested field references like 'farmer.name' (dot in field name).
	 */
	private List<BillRepository.FarmerBreakdownResult> getFarmerBreakdown(LocalDateTime start, LocalDateTime end) {
		Aggregation aggregation = Aggregation.newAggregation(
				Aggregation.match(Criteria.where("createdAt").gte(start).lte(end)),
				Aggregation.project()
						.and("farmerId").as("farmerId")
						.and("farmer.name").as("fName")
						.and("farmer.mobileNumber").as("fMobile")
						.and(ConvertOperators.ToDouble.toDouble("$netAmount")).as("netAmountDouble")
						.and(ConvertOperators.ToDouble.toDouble("$finalNetWeight")).as("finalNetWeightDouble"),
				Aggregation.group("farmerId")
						.first("fName").as("farmerName")
						.first("fMobile").as("mobileNumber")
						.count().as("billCount")
						.sum("netAmountDouble").as("totalAmount")
						.sum("finalNetWeightDouble").as("totalWeight"),
				Aggregation.sort(Sort.Direction.DESC, "totalAmount")
		);
		return mongoTemplate.aggregate(aggregation, "bills", BillRepository.FarmerBreakdownResult.class).getMappedResults();
	}
}
