package com.bananabill.common.service;

import com.bananabill.common.config.BillingConfig;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Bill Calculation Service - Pure calculation logic
 */
@Service
public class BillCalculationService implements IBillCalculationService {

    private final BillingConfig billingConfig;

    public BillCalculationService(BillingConfig billingConfig) {
        this.billingConfig = billingConfig;
    }

    @Override
    public BigDecimal calculateBaseNetWeight(BigDecimal grossWeight, BigDecimal pattiWeight, int boxCount,
            BigDecimal boxWeightKg) {
        BigDecimal totalBoxWeight = boxWeightKg.multiply(BigDecimal.valueOf(boxCount));
        BigDecimal result = grossWeight.subtract(pattiWeight).subtract(totalBoxWeight);
        return result.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : result;
    }

    @Override
    public BigDecimal calculateDandaWeight(BigDecimal baseNetWeight, BigDecimal dandaPercentage) {
        return baseNetWeight.multiply(dandaPercentage)
                .setScale(billingConfig.getWeightScale(), billingConfig.getRoundingMode());
    }

    @Override
    public BigDecimal calculateChargeableWeight(BigDecimal baseNetWeight, BigDecimal dandaWeight,
            BigDecimal tutWastage) {
        return baseNetWeight.add(dandaWeight).add(tutWastage);
    }

    @Override
    public BigDecimal calculateTotalAmount(BigDecimal chargeableWeight, BigDecimal ratePerKg) {
        return chargeableWeight.multiply(ratePerKg)
                .setScale(billingConfig.getMoneyScale(), billingConfig.getRoundingMode());
    }

    @Override
    public BigDecimal calculateNetAmount(BigDecimal totalAmount, BigDecimal majuri) {
        BigDecimal result = totalAmount.subtract(majuri);
        return result.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : result;
    }

    @Override
    public IBillCalculationService.BillCalculationResult calculateBill(BigDecimal grossWeight, BigDecimal pattiWeight,
            int boxCount, BigDecimal tutWastage, BigDecimal ratePerKg, BigDecimal majuri,
            BigDecimal boxWeightKg, BigDecimal dandaPercentage) {

        BigDecimal baseNetWeight = calculateBaseNetWeight(grossWeight, pattiWeight, boxCount, boxWeightKg);
        BigDecimal dandaWeight = calculateDandaWeight(baseNetWeight, dandaPercentage);
        BigDecimal chargeableWeight = calculateChargeableWeight(baseNetWeight, dandaWeight, tutWastage);
        BigDecimal totalAmount = calculateTotalAmount(chargeableWeight, ratePerKg);
        BigDecimal netAmount = calculateNetAmount(totalAmount, majuri);

        return new BillCalculationResult(
                baseNetWeight, dandaWeight, chargeableWeight, totalAmount, netAmount);
    }

    @Override
    public BigDecimal scaleWeight(BigDecimal value) {
        return value.setScale(billingConfig.getWeightScale(), billingConfig.getRoundingMode());
    }

    @Override
    public BigDecimal scaleMoney(BigDecimal value) {
        return value.setScale(billingConfig.getMoneyScale(), billingConfig.getRoundingMode());
    }

}
