package com.bananabill.controller;

import com.bananabill.common.dto.CreateBillRequest;
import com.bananabill.common.dto.UpdateBillRequest;
import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.dto.response.BillResponse;
import com.bananabill.common.model.Bill;
import com.bananabill.common.model.Farmer;
import com.bananabill.common.model.PaymentStatus;
import com.bananabill.common.service.BillEventProducer;
import com.bananabill.common.service.IBillService;
import com.bananabill.common.service.IWhatsAppService;
import com.bananabill.common.util.DateRangeParser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Bill Controller - REST API for bill management
 * Clean architecture with proper error handling via GlobalExceptionHandler
 */
@RestController
@RequestMapping("/bills")
@Validated
@RequiredArgsConstructor
public class BillController {

    private static final Logger log = LoggerFactory.getLogger(BillController.class);

    private final IBillService billService;
    private final IWhatsAppService whatsAppService;
    private final BillEventProducer billEventProducer;

    // ===================== CRUD OPERATIONS =====================

    /**
     * Create new bill
     * POST /api/bills
     */
    @PostMapping
    public ResponseEntity<ApiResponse<BillResponse>> createBill(@Valid @RequestBody CreateBillRequest request) {
        log.info("Creating bill for farmer: {}", request.getFarmerId());

        Bill bill = billService.createBill(request);

        log.info("Bill created: {}", bill.getBillNumber());
        return ResponseEntity.ok(ApiResponse.success("Bill created successfully", BillResponse.from(bill)));
    }

    /**
     * Create new bill asynchronously
     * POST /api/bills/async
     */
    @PostMapping("/async")
    public ResponseEntity<ApiResponse<Map<String, String>>> createBillAsync(
            @Valid @RequestBody CreateBillRequest request) {
        log.info("Received async bill creation request for farmer: {}", request.getFarmerId());

        String userId = com.bananabill.common.util.SecurityUtils.getCurrentUser().getId();
        String traceId = java.util.UUID.randomUUID().toString();

        com.bananabill.common.event.BillCreationEvent event = new com.bananabill.common.event.BillCreationEvent(request, userId,
                traceId);
        billEventProducer.publishBillCreation(event);

        return ResponseEntity.accepted()
                .body(ApiResponse.success("Bill creation request accepted",
                        Map.of("traceId", traceId, "status", "ACCEPTED")));
    }

    /**
     * Get bill by ID
     * GET /api/bills/{id}
     */
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<BillResponse>> getBillById(@PathVariable String id) {
        log.debug("Fetching bill by ID: {}", id);

        Bill bill = billService.getBillById(id);

        return ResponseEntity.ok(ApiResponse.success(BillResponse.from(bill)));
    }

    /**
     * Get bill by bill number
     * GET /api/bills/number/{billNumber}
     */
    @GetMapping("/number/{billNumber}")
    public ResponseEntity<ApiResponse<BillResponse>> getBillByNumber(@PathVariable String billNumber) {
        log.debug("Fetching bill by number: {}", billNumber);

        Bill bill = billService.getBillByNumber(billNumber);

        return ResponseEntity.ok(ApiResponse.success(BillResponse.from(bill)));
    }

    /**
     * Update bill
     * PUT /api/bills/{id}
     */
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<BillResponse>> updateBill(
            @PathVariable String id,
            @Valid @RequestBody UpdateBillRequest request) {
        log.info("Updating bill: {}", id);

        Bill updatedBill = billService.updateBill(id, request);

        log.info("Bill updated: {}", updatedBill.getBillNumber());
        return ResponseEntity.ok(ApiResponse.success("Bill updated successfully", BillResponse.from(updatedBill)));
    }

    /**
     * Delete bill
     * DELETE /api/bills/{id}
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteBill(@PathVariable String id) {
        log.info("Deleting bill: {}", id);

        billService.deleteBill(id);

        return ResponseEntity.noContent().build();
    }

    // ===================== QUERY OPERATIONS =====================

    /**
     * Get bills by farmer mobile (paginated)
     * GET /api/bills/farmer/{mobile}?page=0&size=20
     */
    @GetMapping("/farmer/{mobile}")
    public ResponseEntity<ApiResponse<Page<BillResponse>>> getBillsByFarmerMobile(
            @PathVariable String mobile,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        log.debug("Fetching bills for farmer mobile: ******{}", mobile.substring(Math.max(0, mobile.length() - 4)));

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Bill> bills = billService.getBillsByFarmerMobile(mobile, pageable);
        Page<BillResponse> responses = bills.map(BillResponse::from);

        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Get recent bills
     * GET /api/bills/recent?limit=10
     */
    @GetMapping("/recent")
    public ResponseEntity<ApiResponse<List<BillResponse>>> getRecentBills(
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        log.debug("Fetching {} recent bills", limit);

        List<Bill> bills = billService.getRecentBills(limit);
        List<BillResponse> responses = bills.stream().map(BillResponse::from).toList();

        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Filter bills by date range (paginated)
     * GET /api/bills/filter?startDate=2024-01-01&endDate=2024-01-31&page=0&size=20
     */
    @GetMapping("/filter")
    public ResponseEntity<ApiResponse<Page<BillResponse>>> filterBillsByDateRange(
            @RequestParam String startDate,
            @RequestParam String endDate,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        log.debug("Filtering bills: {} to {}", startDate, endDate);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Bill> bills = billService.getBillsByDateRange(startDate, endDate, pageable);
        Page<BillResponse> responses = bills.map(BillResponse::from);

        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    // ===================== STATISTICS =====================

    /**
     * Get today's stats
     * GET /api/bills/stats/today
     */
    @GetMapping("/stats/today")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getTodayStats() {
        Long count = billService.getTodayBillsCount();

        return ResponseEntity.ok(ApiResponse.success(Map.of("count", count)));
    }

    /**
     * Get total stats
     * GET /api/bills/stats/total
     */
    @GetMapping("/stats/total")
    public ResponseEntity<ApiResponse<Map<String, Long>>> getTotalStats() {
        Long count = billService.getTotalBillsCount();

        return ResponseEntity.ok(ApiResponse.success(Map.of("count", count)));
    }

    /**
     * Get unpaid stats
     * GET /api/bills/stats/unpaid
     */
    @GetMapping("/stats/unpaid")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUnpaidStats() {
        Map<String, Object> stats = Map.of(
                "count", billService.getUnpaidCount(),
                "totalAmount", billService.getTotalUnpaidAmount());

        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    // ===================== PAYMENT OPERATIONS =====================

    /**
     * Mark bill as paid
     * POST /api/bills/{id}/mark-paid
     */
    @PostMapping("/{id}/mark-paid")
    public ResponseEntity<ApiResponse<BillResponse>> markAsPaid(@PathVariable String id) {
        log.info("Marking bill as paid: {}", id);

        Bill bill = billService.markAsPaid(id);

        return ResponseEntity.ok(ApiResponse.success("Bill marked as paid", BillResponse.from(bill)));
    }

    /**
     * Record partial payment
     * POST /api/bills/{id}/record-payment?amount=5000
     */
    @PostMapping("/{id}/record-payment")
    public ResponseEntity<ApiResponse<BillResponse>> recordPayment(
            @PathVariable String id,
            @RequestParam BigDecimal amount) {
        log.info("Recording payment for bill {}: {}", id, amount);

        Bill bill = billService.recordPayment(id, amount);

        return ResponseEntity.ok(ApiResponse.success("Payment recorded", BillResponse.from(bill)));
    }

    /**
     * Get unpaid bills (paginated)
     * GET /api/bills/unpaid?page=0&size=20
     */
    @GetMapping("/unpaid")
    public ResponseEntity<ApiResponse<Page<BillResponse>>> getUnpaidBills(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Bill> bills = billService.getUnpaidBills(pageable);
        Page<BillResponse> responses = bills.map(BillResponse::from);

        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Get overdue bills (paginated)
     * GET /api/bills/overdue?page=0&size=20
     */
    @GetMapping("/overdue")
    public ResponseEntity<ApiResponse<Page<BillResponse>>> getOverdueBills(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Bill> bills = billService.getOverdueBills(pageable);
        Page<BillResponse> responses = bills.map(BillResponse::from);

        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    /**
     * Set due date for bill
     * POST /api/bills/{id}/set-due-date?dueDate=2024-12-31T23:59:59
     */
    @PostMapping("/{id}/set-due-date")
    public ResponseEntity<ApiResponse<BillResponse>> setDueDate(
            @PathVariable String id,
            @RequestParam String dueDate) {
        log.info("Setting due date for bill {}: {}", id, dueDate);

        LocalDateTime due = LocalDateTime.parse(dueDate);
        Bill bill = billService.setDueDate(id, due);

        return ResponseEntity.ok(ApiResponse.success("Due date set", BillResponse.from(bill)));
    }

    /**
     * Send bill to WhatsApp
     * POST /api/bills/{id}/send-whatsapp
     * Body: { "imageUrl": "data:image/png;base64,..." }
     */
    @PostMapping("/{id}/send-whatsapp")
    public ResponseEntity<ApiResponse<Map<String, String>>> sendBillToWhatsApp(
            @PathVariable String id,
            @RequestBody Map<String, String> body) {
        log.info("Sending bill {} to WhatsApp", id);

        String imageUrl = body.get("imageUrl");
        Bill bill = billService.getBillById(id);
        whatsAppService.sendBillToFarmer(bill, imageUrl);

        Map<String, String> result = Map.of(
                "message", "Bill sent to WhatsApp successfully!",
                "phone", bill.getFarmer().getMobileNumber());

        return ResponseEntity.ok(ApiResponse.success("WhatsApp sent", result));
    }

    /**
     * Send payment confirmation via WhatsApp
     * POST /api/bills/{id}/send-confirmation
     */
    @PostMapping("/{id}/send-confirmation")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendPaymentConfirmation(@PathVariable String id) {
        log.info("Sending payment confirmation for bill: {}", id);

        Bill bill = billService.getBillById(id);
        whatsAppService.sendPaymentConfirmation(bill);

        Map<String, Object> result = Map.of(
                "success", true,
                "message", "Payment confirmation sent to " + bill.getFarmer().getName(),
                "phone", bill.getFarmer().getMobileNumber());

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    // ===================== REPORTS =====================

    /**
     * Get farmer report with custom filters and pagination.
     * 
     * @param farmerId      ID of the farmer
     * @param startDate     Optional start date (ISO string)
     * @param endDate       Optional end date (ISO string)
     * @param paymentStatus Optional comma-separated payment statuses
     * @param page          page number
     * @param size          page size
     * @return map containing farmer details, bill list and statistics
     */
    @GetMapping("/farmer-report/{farmerId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getFarmerReport(
            @PathVariable String farmerId,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.debug("Generating farmer report for: {}", farmerId);

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRangeParser.DateRange range = DateRangeParser.parse(startDate, endDate);
        Map<String, Object> report = billService.getFarmerReport(
                farmerId, range.startDate(), range.endDate(), paymentStatus, pageable);

        return ResponseEntity.ok(ApiResponse.success(report));
    }

    /**
     * Search bills with advanced filters and pagination.
     * 
     * @param mobileNumber  Optional mobile number filter
     * @param startDate     Optional start date
     * @param endDate       Optional end date
     * @param paymentStatus Optional comma-separated payment status
     * @param page          page number
     * @param size          page size
     * @return map containing paginated bills and summary statistics
     */
    @GetMapping("/search-with-filters")
    public ResponseEntity<ApiResponse<Map<String, Object>>> searchBillsWithFilters(
            @RequestParam(required = false) String mobileNumber,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.debug("Searching bills with filters");

        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        DateRangeParser.DateRange range = DateRangeParser.parse(startDate, endDate);
        Map<String, Object> result = billService.searchBillsWithFilters(
                mobileNumber, range.startDate(), range.endDate(), paymentStatus, pageable);

        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
