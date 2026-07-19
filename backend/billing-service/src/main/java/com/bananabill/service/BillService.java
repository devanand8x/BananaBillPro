package com.bananabill.service;

import com.bananabill.common.config.CacheConfig;
import com.bananabill.common.dto.CreateBillRequest;
import com.bananabill.common.dto.UpdateBillRequest;
import com.bananabill.common.exception.BillException;
import com.bananabill.common.model.Bill;
import com.bananabill.common.model.Farmer;
import com.bananabill.common.model.MonthIndex;
import com.bananabill.common.model.PaymentHistory;
import com.bananabill.common.model.PaymentStatus;
import com.bananabill.common.model.SystemSettings;
import com.bananabill.common.model.User;
import com.bananabill.common.repository.BillRepository;
import com.bananabill.common.repository.FarmerRepository;
import com.bananabill.common.repository.MonthIndexRepository;
import com.bananabill.common.repository.UserRepository;
import com.bananabill.common.service.IBillCalculationService;
import com.bananabill.common.service.ICounterService;
import com.bananabill.common.service.IBillService;
import com.bananabill.common.service.PaymentService;
import com.bananabill.common.service.SystemSettingsService;
import com.bananabill.common.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.ConvertOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Bill Service - Orchestrator for bill operations
 * 
 * This service acts as a facade, delegating to specialized services:
 * - IBillCalculationService: Weight and amount calculations
 * - PaymentService: Payment recording and status management
 * - BillQueryService: Read-only queries and reports
 * 
 * DOMAIN FORMULA (preserved, not modified):
 * Chargeable Weight = Net Weight + Danda + Tut (ADD, not subtract)
 */
@Service
@Transactional
public class BillService implements IBillService {

    private static final Logger logger = LoggerFactory.getLogger(BillService.class);

    private final BillRepository billRepository;
    private final FarmerRepository farmerRepository;
    private final UserRepository userRepository;
    private final ICounterService counterService;
    private final IBillCalculationService calculationService;
    private final PaymentService paymentService;
    private final SystemSettingsService settingsService;
    private final MonthIndexRepository monthIndexRepository;
    private final MongoTemplate mongoTemplate;

    public BillService(
            BillRepository billRepository,
            FarmerRepository farmerRepository,
            com.bananabill.common.repository.UserRepository userRepository,
            ICounterService counterService,
            IBillCalculationService calculationService,
            PaymentService paymentService,
            SystemSettingsService settingsService,
            MonthIndexRepository monthIndexRepository,
            MongoTemplate mongoTemplate) {
        this.billRepository = billRepository;
        this.farmerRepository = farmerRepository;
        this.userRepository = userRepository;
        this.counterService = counterService;
        this.calculationService = calculationService;
        this.paymentService = paymentService;
        this.settingsService = settingsService;
        this.monthIndexRepository = monthIndexRepository;
        this.mongoTemplate = mongoTemplate;
    }

    // ==================== BILL CREATION ====================

    /**
     * Create a new bill with all calculations performed server-side
     */
    @Caching(evict = {
            @CacheEvict(value = CacheConfig.BILL_STATS, allEntries = true),
            @CacheEvict(value = CacheConfig.RECENT_BILLS, allEntries = true)
    })
    @Transactional
    public Bill createBill(CreateBillRequest request) {
        User currentUser = getCurrentUser();
        return processBillCreation(request, currentUser);
    }

    /**
     * Async bill creation triggered by RabbitMQ consumer
     */
    @Caching(evict = {
            @CacheEvict(value = CacheConfig.BILL_STATS, allEntries = true),
            @CacheEvict(value = CacheConfig.RECENT_BILLS, allEntries = true)
    })
    @Transactional
    public Bill createBillAsync(CreateBillRequest request, String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found for async bill creation: " + userId));
        return processBillCreation(request, user);
    }

    /**
     * Async bill creation with idempotency traceId.
     * Stamps traceId into the bill remark so duplicate events can be detected.
     */
    @Caching(evict = {
            @CacheEvict(value = CacheConfig.BILL_STATS, allEntries = true),
            @CacheEvict(value = CacheConfig.RECENT_BILLS, allEntries = true)
    })
    @Transactional
    public Bill createBillAsync(CreateBillRequest request, String userId, String traceId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found for async bill creation: " + userId));
        // Stamp traceId so consumer can detect duplicate events
        if (traceId != null && !traceId.isBlank()) {
            String existing = request.getRemark() != null ? request.getRemark() : "";
            request.setRemark(("traceId:" + traceId +
                    (existing.isBlank() ? "" : " | " + existing)).trim());
        }
        return processBillCreation(request, user);
    }

    /**
     * Internal logic for bill creation, shared between sync and async flows.
     * 
     * @param request     the creation request with bill details
     * @param currentUser the user responsible for the action
     * @return the saved Bill entity
     */
    private Bill processBillCreation(CreateBillRequest request, User currentUser) {
        Farmer farmer = farmerRepository.findById(request.getFarmerId())
                .orElseThrow(() -> BillException.farmerNotFound(request.getFarmerId()));

        String billNumber = counterService.generateBillNumber();

        // Extract and validate inputs
        SystemSettings settings = settingsService.getSettings();

        BigDecimal grossWeight = ensureNotNull(request.getGrossWeight(), "grossWeight");
        BigDecimal pattiWeight = defaultIfNull(request.getPattiWeight(), BigDecimal.ZERO);
        BigDecimal tutWastage = (request.getTutWastage() == null
                || request.getTutWastage().compareTo(BigDecimal.ZERO) == 0)
                        ? settings.getDefaultTutWastage()
                        : request.getTutWastage();
        BigDecimal ratePerKg = ensureNotNull(request.getRatePerKg(), "ratePerKg");
        BigDecimal majuri = (request.getMajuri() == null || request.getMajuri().compareTo(BigDecimal.ZERO) == 0)
                ? settings.getDefaultMajuri()
                : request.getMajuri();
        int boxCount = request.getBoxCount() != null ? request.getBoxCount() : 0;

        // Snapshots: use request values if provided, otherwise fallback to current
        // settings
        BigDecimal dandaPercentage = request.getDandaPercentage() != null
                ? request.getDandaPercentage()
                : settings.getDandaPercentage();
        BigDecimal boxWeightKg = request.getBoxWeightKg() != null
                ? request.getBoxWeightKg()
                : settings.getBoxWeightKg();

        // Delegate calculations to BillCalculationService
        IBillCalculationService.BillCalculationResult calc = calculationService.calculateBill(
                grossWeight, pattiWeight, boxCount, tutWastage, ratePerKg, majuri,
                boxWeightKg, dandaPercentage);

        // Build bill entity
        Bill bill = buildBill(request, billNumber, calc, farmer, currentUser);
        bill.setDandaPercentage(dandaPercentage);
        bill.setBoxWeightKg(boxWeightKg);

        logger.info("Creating bill {} for farmer {} by user {}",
                billNumber, farmer.getMobileNumber(), currentUser.getMobileNumber());

        Bill savedBill = billRepository.save(bill);
        upsertMonthIndex(savedBill.getCreatedAt());
        return savedBill;
    }

    private void upsertMonthIndex(LocalDateTime dateTime) {
        int year = dateTime.getYear();
        int month = dateTime.getMonthValue();
        String id = String.format("%d-%02d", year, month);

        if (!monthIndexRepository.existsById(id)) {
            MonthIndex index = new MonthIndex(id, year, month);
            monthIndexRepository.save(index);
            logger.info("Metadata Cache: Created new month index for {}", id);
        }
    }

    /**
     * Update existing bill
     */
    @Caching(evict = {
            @CacheEvict(value = CacheConfig.BILL_STATS, allEntries = true),
            @CacheEvict(value = CacheConfig.RECENT_BILLS, allEntries = true)
    })
    @Transactional
    public Bill updateBill(String id, UpdateBillRequest request) {
        Bill existingBill = billRepository.findById(id)
                .orElseThrow(() -> BillException.notFound(id));

        User currentUser = getCurrentUser();
        // Farmer cannot be changed on update — use the existing bill's farmer
        Farmer farmer = farmerRepository.findById(existingBill.getFarmerId())
                .orElseThrow(() -> BillException.farmerNotFound(existingBill.getFarmerId()));

        // Extract inputs
        BigDecimal grossWeight = ensureNotNull(request.getGrossWeight(), "grossWeight");
        BigDecimal pattiWeight = defaultIfNull(request.getPattiWeight(), BigDecimal.ZERO);
        BigDecimal tutWastage = defaultIfNull(request.getTutWastage(), BigDecimal.ZERO);
        BigDecimal ratePerKg = ensureNotNull(request.getRatePerKg(), "ratePerKg");
        BigDecimal majuri = defaultIfNull(request.getMajuri(), BigDecimal.ZERO);
        int boxCount = request.getBoxCount() != null ? request.getBoxCount() : 0;

        // Recalculate - use snapshots from request or fallback to existing bill's
        // snapshots
        // If both are missing (legacy), fallback to current settings
        SystemSettings settings = settingsService.getSettings();

        BigDecimal dandaPercentage = request.getDandaPercentage() != null
                ? request.getDandaPercentage()
                : (existingBill.getDandaPercentage() != null ? existingBill.getDandaPercentage()
                        : settings.getDandaPercentage());

        BigDecimal boxWeightKg = request.getBoxWeightKg() != null
                ? request.getBoxWeightKg()
                : (existingBill.getBoxWeightKg() != null ? existingBill.getBoxWeightKg() : settings.getBoxWeightKg());

        IBillCalculationService.BillCalculationResult calc = calculationService.calculateBill(
                grossWeight, pattiWeight, boxCount, tutWastage, ratePerKg, majuri,
                boxWeightKg, dandaPercentage);

        // Update bill
        updateBillFields(existingBill, request, calc, farmer, currentUser);
        existingBill.setDandaPercentage(dandaPercentage);
        existingBill.setBoxWeightKg(boxWeightKg);

        logger.info("Bill {} updated by user {}", existingBill.getBillNumber(), currentUser.getMobileNumber());

        return billRepository.save(existingBill);
    }

    /**
     * Delete bill
     */
    @Caching(evict = {
            @CacheEvict(value = CacheConfig.BILL_STATS, allEntries = true),
            @CacheEvict(value = CacheConfig.RECENT_BILLS, allEntries = true)
    })
    public void deleteBill(String id) {
        Bill bill = billRepository.findById(id)
                .orElseThrow(() -> BillException.notFound(id));
        logger.warn("Bill {} deleted by user {}", bill.getBillNumber(), getCurrentUser().getMobileNumber());
        billRepository.delete(bill);
    }

    // ==================== PAYMENT OPERATIONS (Delegate to PaymentService)
    // ====================

    public Bill recordPayment(String billId, BigDecimal amount) {
        return paymentService.recordPayment(billId, amount);
    }

    public Bill markAsPaid(String billId) {
        return paymentService.markAsPaid(billId);
    }

    public Bill updatePaymentStatus(String billId, PaymentStatus status, BigDecimal paidAmount) {
        return paymentService.updatePaymentStatus(billId, status, paidAmount);
    }

    public List<PaymentHistory> getPaymentHistory(String billId) {
        return paymentService.getPaymentHistory(billId);
    }

    // ==================== QUERY OPERATIONS (Inlined from BillQueryService)
    // ====================

    public Bill getBillById(String id) {
        return billRepository.findById(id)
                .orElseThrow(() -> BillException.notFound(id));
    }

    public Bill getBillByNumber(String billNumber) {
        return billRepository.findByBillNumber(billNumber)
                .orElseThrow(() -> BillException.notFound(billNumber));
    }

    public Page<Bill> getBillsByFarmerMobile(String mobile, Pageable pageable) {
        Farmer farmer = farmerRepository.findByMobileNumber(mobile)
                .orElseThrow(() -> BillException.farmerNotFound(mobile));
        return billRepository.findByFarmerId(farmer.getId(), pageable);
    }

    public Page<Bill> getUnpaidBills(Pageable pageable) {
        return billRepository.findUnpaidBillsPaged(pageable);
    }

    public Page<Bill> getOverdueBills(Pageable pageable) {
        return billRepository.findByDueDateBeforeAndPaymentStatusNot(
                LocalDateTime.now(), PaymentStatus.PAID, pageable);
    }

    @Cacheable(value = CacheConfig.RECENT_BILLS, key = "#limit")
    public List<Bill> getRecentBills(int limit) {
        return billRepository.findRecentBills(
                org.springframework.data.domain.PageRequest.of(0, limit));
    }

    @Cacheable(value = CacheConfig.RECENT_BILLS, key = "#farmerId + '-' + #limit")
    public List<Bill> getRecentBillsByFarmer(String farmerId, int limit) {
        return billRepository.findRecentByFarmer(farmerId,
                org.springframework.data.domain.PageRequest.of(0, limit));
    }

    @Cacheable(value = CacheConfig.BILL_STATS, key = "'todayCount'")
    public Long getTodayBillsCount() {
        return billRepository.countByCreatedAtAfter(LocalDateTime.now().toLocalDate().atStartOfDay());
    }

    @Cacheable(value = CacheConfig.BILL_STATS, key = "'totalCount'")
    public Long getTotalBillsCount() {
        return billRepository.count();
    }

    @Cacheable(value = CacheConfig.BILL_STATS, key = "'unpaidCount'")
    public Long getUnpaidCount() {
        return billRepository.countUnpaidBills();
    }

    @Cacheable(value = CacheConfig.BILL_STATS, key = "'unpaidAmount'")
    public BigDecimal getTotalUnpaidAmount() {
        // Use MongoDB aggregation to compute sum server-side (Global)
        return billRepository.getGlobalStats(null, null, PaymentStatus.UNPAID)
                .map(res -> res.totalAmount)
                .orElse(BigDecimal.ZERO);
    }

    public Page<Bill> getBillsByDateRange(String startDateStr, String endDateStr, Pageable pageable) {
        LocalDateTime startDate = parseStartDate(startDateStr);
        LocalDateTime endDate = parseEndDate(endDateStr);
        return billRepository.findByDateRangeFilteredPaged(startDate, endDate, null, pageable);
    }

    public Map<String, Object> getFarmerReport(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, String paymentStatus, Pageable pageable) {
        Map<String, Object> report = new java.util.HashMap<>();
        Farmer farmer = farmerRepository.findById(farmerId).orElse(null);
        report.put("farmer", farmer);

        // Parse payment status for DB query
        PaymentStatus statusEnum = null;
        boolean isFiltered = startDate != null || endDate != null;
        if (paymentStatus != null && !paymentStatus.isEmpty() && !paymentStatus.equalsIgnoreCase("ALL")) {
            try {
                statusEnum = PaymentStatus.valueOf(paymentStatus.toUpperCase());
                isFiltered = true;
            } catch (IllegalArgumentException ignored) {
                // Invalid status - treat as no filter
            }
        }

        // Push ALL filtering to MongoDB using compound query (Paginated)
        Page<Bill> billsPage = billRepository.findByFarmerFilteredPaged(farmerId, startDate, endDate, statusEnum,
                pageable);

        // Get aggregate totals using MongoDB Aggregation (OOM Prevention)
        BillRepository.FarmerStatsResult stats = getFarmerStatsDynamic(farmerId, startDate, endDate, statusEnum);

        // Get unfiltered count efficiently
        long totalBillsUnfiltered = billRepository.countByFarmerId(farmerId);

        report.put("bills", billsPage.getContent());
        report.put("currentPage", billsPage.getNumber());
        report.put("totalElements", billsPage.getTotalElements());
        report.put("totalBills", billsPage.getTotalElements());
        report.put("totalPages", billsPage.getTotalPages());
        report.put("totalBillsUnfiltered", totalBillsUnfiltered);
        report.put("isFiltered", isFiltered);

        report.put("totalAmount", stats.totalAmount != null ? stats.totalAmount : BigDecimal.ZERO);
        report.put("totalWeight", stats.totalWeight != null ? stats.totalWeight : BigDecimal.ZERO);
        
        // Calculate unpaid amount using MongoDB aggregation across ALL bills (not just current page)
        // This prevents incorrect totals when bills span multiple pages
        BillRepository.FarmerStatsResult unpaidStats = getFarmerStatsDynamic(
                farmerId, startDate, endDate, PaymentStatus.UNPAID);

        BigDecimal unpaidAmount = unpaidStats.totalAmount != null ? unpaidStats.totalAmount : BigDecimal.ZERO;
        long unpaidBillCount = unpaidStats.count != null ? unpaidStats.count : 0;
        report.put("unpaidAmount", unpaidAmount);
        report.put("unpaidBills", unpaidBillCount);

        return report;
    }

    public Map<String, Object> searchBillsWithFilters(String mobileNumber, LocalDateTime startDate,
            LocalDateTime endDate, String paymentStatus, Pageable pageable) {
        Map<String, Object> result = new java.util.HashMap<>();
        Page<Bill> billsPage;

        // Parse payment status for DB query
        PaymentStatus statusEnum = null;
        if (paymentStatus != null && !paymentStatus.trim().isEmpty()) {
            try {
                statusEnum = PaymentStatus.valueOf(paymentStatus.toUpperCase());
            } catch (IllegalArgumentException ignored) {
                // Invalid status - treat as no filter
            }
        }

        if (mobileNumber != null && !mobileNumber.trim().isEmpty()) {
            Farmer farmer = farmerRepository.findByMobileNumber(mobileNumber).orElse(null);
            if (farmer != null) {
                billsPage = billRepository.findByFarmerFilteredPaged(
                        farmer.getId(), startDate, endDate, statusEnum, pageable);
                result.put("farmer", farmer);
            } else {
                result.put("bills", List.of());
                result.put("count", 0);
                return result;
            }
        } else {
            // No farmer specified - use date range filtered query (paginated)
            billsPage = billRepository.findByDateRangeFilteredPaged(startDate, endDate, statusEnum, pageable);
        }

        result.put("bills", billsPage.getContent());
        result.put("currentPage", billsPage.getNumber());
        result.put("totalElements", billsPage.getTotalElements());
        result.put("totalPages", billsPage.getTotalPages());
        return result;
    }

    // ==================== ADDITIONAL OPERATIONS ====================

    public Bill setDueDate(String billId, LocalDateTime dueDate) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> BillException.notFound(billId));
        bill.setDueDate(dueDate);
        bill.setUpdatedAt(LocalDateTime.now());
        return billRepository.save(bill);
    }

    public Bill updateLastReminderSent(String billId) {
        Bill bill = billRepository.findById(billId)
                .orElseThrow(() -> BillException.notFound(billId));
        bill.setLastReminderSent(LocalDateTime.now());
        return billRepository.save(bill);
    }

    // ==================== PRIVATE HELPERS ====================

    private User getCurrentUser() {
        return SecurityUtils.getCurrentUser();
    }

    private BigDecimal ensureNotNull(BigDecimal value, String fieldName) {
        if (value == null) {
            throw BillException.invalidInput(fieldName, "cannot be null");
        }
        return value;
    }

    private BigDecimal defaultIfNull(BigDecimal value, BigDecimal defaultValue) {
        return value != null ? value : defaultValue;
    }

    private LocalDateTime parseStartDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty())
            return null;
        return java.time.LocalDate.parse(dateStr).atStartOfDay();
    }

    private LocalDateTime parseEndDate(String dateStr) {
        if (dateStr == null || dateStr.isEmpty())
            return null;
        return java.time.LocalDate.parse(dateStr).atTime(java.time.LocalTime.MAX);
    }

    private Bill buildBill(CreateBillRequest request, String billNumber,
            IBillCalculationService.BillCalculationResult calc, Farmer farmer, User user) {
        Bill bill = new Bill();
        bill.setBillNumber(billNumber);
        bill.setFarmerId(farmer.getId());
        bill.setFarmer(farmer);
        bill.setVehicleNumber(request.getVehicleNumber());
        bill.setGrossWeight(request.getGrossWeight());
        bill.setPattiWeight(defaultIfNull(request.getPattiWeight(), BigDecimal.ZERO));
        bill.setBoxCount(request.getBoxCount() != null ? request.getBoxCount() : 0);
        bill.setNetWeight(calc.baseNetWeight());
        bill.setDandaWeight(calc.dandaWeight());
        bill.setTutWastage(defaultIfNull(request.getTutWastage(), BigDecimal.ZERO));
        bill.setFinalNetWeight(calc.chargeableWeight());
        bill.setRatePerKg(request.getRatePerKg());
        bill.setTotalAmount(calc.totalAmount());
        bill.setMajuri(defaultIfNull(request.getMajuri(), BigDecimal.ZERO));
        bill.setNetAmount(calc.netAmount());
        bill.setCreatedBy(user.getId());
        bill.setPaymentStatus(PaymentStatus.UNPAID);
        bill.setPaidAmount(BigDecimal.ZERO);
        bill.setCreatedAt(LocalDateTime.now());
        bill.setRemark(request.getRemark());
        return bill;
    }

    private void updateBillFields(Bill bill, UpdateBillRequest request,
            IBillCalculationService.BillCalculationResult calc, Farmer farmer, User currentUser) {
        // farmerId intentionally NOT set — cannot change farmer on update
        bill.setVehicleNumber(request.getVehicleNumber());
        bill.setGrossWeight(calculationService.scaleWeight(request.getGrossWeight()));
        bill.setPattiWeight(calculationService.scaleWeight(defaultIfNull(request.getPattiWeight(), BigDecimal.ZERO)));
        bill.setBoxCount(request.getBoxCount() != null ? request.getBoxCount() : 0);
        bill.setNetWeight(calculationService.scaleWeight(calc.baseNetWeight()));
        bill.setDandaWeight(calculationService.scaleWeight(calc.dandaWeight()));
        bill.setTutWastage(calculationService.scaleWeight(defaultIfNull(request.getTutWastage(), BigDecimal.ZERO)));
        bill.setFinalNetWeight(calculationService.scaleWeight(calc.chargeableWeight()));
        bill.setRatePerKg(calculationService.scaleWeight(request.getRatePerKg()));
        bill.setTotalAmount(calculationService.scaleMoney(calc.totalAmount()));
        bill.setMajuri(calculationService.scaleMoney(defaultIfNull(request.getMajuri(), BigDecimal.ZERO)));
        bill.setNetAmount(calculationService.scaleMoney(calc.netAmount()));
        bill.setFarmer(farmer);
        bill.setUpdatedAt(LocalDateTime.now());
        bill.setUpdatedBy(currentUser.getId());
    }

    private BillRepository.FarmerStatsResult getFarmerStatsDynamic(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, PaymentStatus status) {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("farmerId").is(farmerId));
        
        if (startDate != null) {
            criteriaList.add(Criteria.where("createdAt").gte(startDate));
        }
        if (endDate != null) {
            criteriaList.add(Criteria.where("createdAt").lte(endDate));
        }
        if (status != null) {
            criteriaList.add(Criteria.where("paymentStatus").is(status.name()));
        }
        
        Criteria criteria = new Criteria().andOperator(criteriaList.toArray(new Criteria[0]));
        
        Aggregation aggregation = Aggregation.newAggregation(
            Aggregation.match(criteria),
            Aggregation.project()
                .and(ConvertOperators.ToDouble.toDouble("$netAmount")).as("netAmountDouble")
                .and(ConvertOperators.ToDouble.toDouble("$finalNetWeight")).as("finalNetWeightDouble"),
            Aggregation.group()
                .sum("netAmountDouble").as("totalAmount")
                .sum("finalNetWeightDouble").as("totalWeight")
                .count().as("count")
        );
        
        AggregationResults<BillRepository.FarmerStatsResult> results = mongoTemplate.aggregate(
            aggregation, "bills", BillRepository.FarmerStatsResult.class);
        
        BillRepository.FarmerStatsResult stats = results.getUniqueMappedResult();
        return stats != null ? stats : new BillRepository.FarmerStatsResult();
    }

    /**
     * Bulk-marks all bills of a deleted farmer as orphaned.
     * Called by {@link com.bananabill.consumer.FarmerDeletedEventConsumer}
     * when a farmer.deleted event arrives from farmer-service.
     *
     * Uses MongoDB updateMany — single round-trip regardless of bill count.
     *
     * @param farmerId the ID of the deleted farmer
     * @return number of bills updated
     */
    public int markBillsAsOrphaned(String farmerId) {
        Query query = new Query(Criteria.where("farmerId").is(farmerId)
                .and("farmerDeleted").is(false));
        Update update = new Update().set("farmerDeleted", true);
        long updatedCount = mongoTemplate.updateMulti(query, update, Bill.class).getModifiedCount();
        logger.info("markBillsAsOrphaned: {} bills updated for farmerId={}", updatedCount, farmerId);
        return (int) updatedCount;
    }
}
