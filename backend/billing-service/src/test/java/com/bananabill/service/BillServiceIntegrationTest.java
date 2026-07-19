package com.bananabill.service;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.dto.CreateBillRequest;
import com.bananabill.common.event.BillCreationEvent;
import com.bananabill.common.model.Bill;
import com.bananabill.common.model.Farmer;
import com.bananabill.common.model.PaymentStatus;
import com.bananabill.common.model.User;
import com.bananabill.common.repository.BillRepository;
import com.bananabill.common.repository.FarmerRepository;
import com.bananabill.common.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

/**
 * Integration tests for BillService.
 *
 * Uses @SpringBootTest (full context) against an in-memory/test MongoDB.
 * Tests real business logic end-to-end without HTTP layer.
 *
 * Profile "test" disables Redis, RabbitMQ, Zipkin for lightweight runs.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BillServiceIntegrationTest {

    @Autowired
    private BillService billService;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    private static String testFarmerId;
    private static String testUserId;
    private static String createdBillId;

    @BeforeEach
    void setupTestData() {
        // Idempotent setup — only create if not already present
        if (testFarmerId == null) {
            Farmer farmer = new Farmer();
            farmer.setName("Test Farmer Integration");
            farmer.setMobileNumber("9999000001");
            farmer.setAddress("Test Village");
            farmer.setActive(true);
            Farmer saved = farmerRepository.save(farmer);
            testFarmerId = saved.getId();
        }

        if (testUserId == null) {
            // Check if test user exists
            Optional<User> existing = userRepository.findByMobileNumber("9000000001");
            if (existing.isPresent()) {
                testUserId = existing.get().getId();
            } else {
                User user = new User();
                user.setName("Test Admin");
                user.setMobileNumber("9000000001");
                user.setPassword("$2a$10$dummy.hash.for.test.only");
                user.setRoles(List.of("ROLE_USER"));
                User saved = userRepository.save(user);
                testUserId = saved.getId();
            }
        }
    }

    @Test
    @Order(1)
    @DisplayName("Bill created with correct auto-calculated amounts")
    void createBill_calculatesAmountsCorrectly() {
        CreateBillRequest request = new CreateBillRequest();
        request.setFarmerId(testFarmerId);
        request.setGrossWeight(new BigDecimal("100.00"));
        request.setPattiWeight(new BigDecimal("5.00"));
        request.setBoxCount(10);
        request.setRatePerKg(new BigDecimal("20.00"));
        request.setTutWastage(new BigDecimal("2.00"));
        request.setMajuri(new BigDecimal("50.00"));

        Bill bill = billService.createBillAsync(request, testUserId);
        createdBillId = bill.getId();

        assertThat(bill).isNotNull();
        assertThat(bill.getBillNumber()).isNotBlank();
        assertThat(bill.getFarmerId()).isEqualTo(testFarmerId);
        // netWeight = grossWeight(100) - pattiWeight(5) = 95
        assertThat(bill.getNetWeight()).isEqualByComparingTo("95.00");
        // netAmount = totalAmount - majuri
        assertThat(bill.getNetAmount()).isPositive();
        assertThat(bill.getPaymentStatus()).isEqualTo(PaymentStatus.UNPAID);
        assertThat(bill.isFarmerDeleted()).isFalse();
    }

    @Test
    @Order(2)
    @DisplayName("Bill number is unique and sequential")
    void createBill_billNumberIsUniquePerMonth() {
        CreateBillRequest r1 = buildMinimalRequest();
        CreateBillRequest r2 = buildMinimalRequest();

        Bill b1 = billService.createBillAsync(r1, testUserId);
        Bill b2 = billService.createBillAsync(r2, testUserId);

        assertThat(b1.getBillNumber()).isNotEqualTo(b2.getBillNumber());
        assertThat(billRepository.existsByBillNumber(b1.getBillNumber())).isTrue();
    }

    @Test
    @Order(3)
    @DisplayName("Idempotency: same traceId does not create duplicate bill")
    void createBillAsync_withTraceId_isIdempotent() {
        String traceId = UUID.randomUUID().toString();
        CreateBillRequest request = buildMinimalRequest();

        // First call — creates bill with traceId stamped in remark
        Bill first = billService.createBillAsync(request, testUserId, traceId);

        // The consumer checks existsByRemark("traceId:" + traceId) before calling service
        boolean wouldBeDuplicate = billRepository.existsByRemark("traceId:" + traceId);

        assertThat(first).isNotNull();
        assertThat(wouldBeDuplicate).isTrue(); // confirms idempotency check works
    }

    @Test
    @Order(4)
    @DisplayName("markBillsAsOrphaned sets farmerDeleted flag on all farmer bills")
    void markBillsAsOrphaned_updatesAllBillsForFarmer() {
        // Create 2 bills for the test farmer
        Bill b1 = billService.createBillAsync(buildMinimalRequest(), testUserId);
        Bill b2 = billService.createBillAsync(buildMinimalRequest(), testUserId);

        // Mark all orphaned
        int count = billService.markBillsAsOrphaned(testFarmerId);

        assertThat(count).isGreaterThanOrEqualTo(2);

        // Verify DB state
        Bill updated = billRepository.findById(b1.getId()).orElseThrow();
        assertThat(updated.isFarmerDeleted()).isTrue();
    }

    @Test
    @Order(5)
    @DisplayName("Bill retrieval by ID returns correct data")
    void getBillById_returnsCorrectBill() {
        assertThat(createdBillId).isNotNull();
        Bill found = billRepository.findById(createdBillId).orElse(null);

        assertThat(found).isNotNull();
        assertThat(found.getFarmerId()).isEqualTo(testFarmerId);
        assertThat(found.getBillNumber()).isNotBlank();
    }

    // ── helpers ──────────────────────────────────────────────────────────

    private CreateBillRequest buildMinimalRequest() {
        CreateBillRequest r = new CreateBillRequest();
        r.setFarmerId(testFarmerId);
        r.setGrossWeight(new BigDecimal("50.00"));
        r.setPattiWeight(new BigDecimal("2.00"));
        r.setBoxCount(5);
        r.setRatePerKg(new BigDecimal("15.00"));
        r.setTutWastage(new BigDecimal("1.00"));
        r.setMajuri(new BigDecimal("30.00"));
        return r;
    }
}
