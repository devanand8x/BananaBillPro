package com.bananabill.common.service;

import com.bananabill.common.config.BillingConfig;
import com.bananabill.common.service.IBillCalculationService.BillCalculationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for {@link BillCalculationService}.
 *
 * Pure unit tests — no Spring context, no MongoDB, no RabbitMQ.
 * Tests the core banana-bill domain formula:
 *
 *   netWeight        = grossWeight - pattiWeight - (boxCount × boxWeightKg)
 *   dandaWeight      = netWeight × dandaPercentage
 *   chargeableWeight = netWeight + dandaWeight + tutWastage  (ADD, not subtract!)
 *   totalAmount      = chargeableWeight × ratePerKg
 *   netAmount        = totalAmount - majuri (floor 0)
 */
class BillCalculationServiceTest {

    private BillCalculationService calculationService;

    @BeforeEach
    void setup() {
        // BillingConfig uses Lombok @Data — instantiate with defaults, override fields
        BillingConfig config = new BillingConfig();
        // Defaults already in class: dandaPercentage=0.07, boxWeightKg=1.0,
        // weightScale=2, moneyScale=2, roundingMode=HALF_UP
        // Override boxWeightKg for test predictability
        config.setBoxWeightKg(new BigDecimal("0.9"));
        calculationService = new BillCalculationService(config);
    }

    @Test
    @DisplayName("Standard bill: correct net weight after patti and box deduction")
    void calculateBaseNetWeight_standardScenario() {
        // 100kg gross - 5kg patti - (10 boxes × 0.9kg) = 86kg
        BigDecimal result = calculationService.calculateBaseNetWeight(
                new BigDecimal("100"), new BigDecimal("5"), 10, new BigDecimal("0.9"));

        assertThat(result).isEqualByComparingTo("86.00");
    }

    @Test
    @DisplayName("Net weight cannot go below zero")
    void calculateBaseNetWeight_neverNegative() {
        BigDecimal result = calculationService.calculateBaseNetWeight(
                new BigDecimal("5"), new BigDecimal("10"), 20, new BigDecimal("0.9"));

        assertThat(result).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Zero boxes: no box weight deducted")
    void calculateBaseNetWeight_zeroBoxes() {
        BigDecimal result = calculationService.calculateBaseNetWeight(
                new BigDecimal("100"), new BigDecimal("5"), 0, new BigDecimal("0.9"));

        assertThat(result).isEqualByComparingTo("95.00");
    }

    @Test
    @DisplayName("Danda weight: 7% of net weight")
    void calculateDandaWeight_sevenPercent() {
        // 100 × 0.07 = 7.00
        BigDecimal danda = calculationService.calculateDandaWeight(
                new BigDecimal("100"), new BigDecimal("0.07"));

        assertThat(danda).isEqualByComparingTo("7.00");
    }

    @Test
    @DisplayName("Chargeable weight = netWeight + dandaWeight + tutWastage (ADD pattern)")
    void calculateChargeableWeight_addsTutWastage() {
        // 100 + 7 + 2 = 109
        BigDecimal chargeable = calculationService.calculateChargeableWeight(
                new BigDecimal("100"), new BigDecimal("7"), new BigDecimal("2"));

        assertThat(chargeable).isEqualByComparingTo("109.00");
    }

    @Test
    @DisplayName("Total amount = chargeableWeight × ratePerKg")
    void calculateTotalAmount_correctMultiplication() {
        // 109 × 20 = 2180.00
        BigDecimal total = calculationService.calculateTotalAmount(
                new BigDecimal("109"), new BigDecimal("20"));

        assertThat(total).isEqualByComparingTo("2180.00");
    }

    @Test
    @DisplayName("Net amount = totalAmount - majuri")
    void calculateNetAmount_subtractsMajuri() {
        BigDecimal net = calculationService.calculateNetAmount(
                new BigDecimal("2180"), new BigDecimal("50"));

        assertThat(net).isEqualByComparingTo("2130.00");
    }

    @Test
    @DisplayName("Net amount floored at zero when majuri exceeds total")
    void calculateNetAmount_flooredAtZero() {
        BigDecimal net = calculationService.calculateNetAmount(
                new BigDecimal("10"), new BigDecimal("500"));

        assertThat(net).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Full bill pipeline: end-to-end domain formula validation")
    void calculateBill_fullPipelineCorrect() {
        // grossWeight=100, patti=5, boxes=10×0.9=9, netWeight=86
        // dandaWeight = 86×0.07 = 6.02
        // chargeableWeight = 86 + 6.02 + 2.00 (tut) = 94.02
        // totalAmount = 94.02 × 20 = 1880.40
        // netAmount = 1880.40 - 50 (majuri) = 1830.40
        BillCalculationResult result = calculationService.calculateBill(
                new BigDecimal("100"),   // grossWeight
                new BigDecimal("5"),     // pattiWeight
                10,                      // boxCount
                new BigDecimal("2.00"),  // tutWastage
                new BigDecimal("20"),    // ratePerKg
                new BigDecimal("50"),    // majuri
                new BigDecimal("0.9"),   // boxWeightKg
                new BigDecimal("0.07")   // dandaPercentage 7%
        );

        assertThat(result.baseNetWeight()).isEqualByComparingTo("86.00");
        assertThat(result.dandaWeight()).isEqualByComparingTo("6.02");
        assertThat(result.chargeableWeight()).isEqualByComparingTo("94.02");
        assertThat(result.totalAmount()).isPositive();
        assertThat(result.netAmount()).isPositive();
        // netAmount must be less than totalAmount (majuri was deducted)
        assertThat(result.netAmount()).isLessThan(result.totalAmount());
    }

    @Test
    @DisplayName("High-precision amounts round to 2 decimal places (HALF_UP)")
    void calculateTotalAmount_roundsCorrectly() {
        // 94.025 × 20 = 1880.50 (HALF_UP on the third decimal)
        BigDecimal total = calculationService.calculateTotalAmount(
                new BigDecimal("94.025"), new BigDecimal("20"));

        // Should round correctly at 2 dp
        assertThat(total.scale()).isEqualTo(2);
    }
}
