package com.bananabill.common.service;

import java.math.BigDecimal;

/**
 * Bill Calculation Service Interface — Defines the contract for pure bill calculation logic.
 *
 * <p>Provides methods for computing weights, amounts, and scaling values
 * according to the configured billing rules.</p>
 */
public interface IBillCalculationService {

    /**
     * Calculate the base net weight after subtracting patti weight and box weight.
     *
     * @param grossWeight the gross weight of the goods
     * @param pattiWeight the patti (tare) weight to subtract
     * @param boxCount    the number of boxes
     * @param boxWeightKg the weight per box in kilograms
     * @return the base net weight, floored at zero
     */
    BigDecimal calculateBaseNetWeight(BigDecimal grossWeight, BigDecimal pattiWeight, int boxCount,
            BigDecimal boxWeightKg);

    /**
     * Calculate the danda weight based on a percentage of the base net weight.
     *
     * @param baseNetWeight    the base net weight
     * @param dandaPercentage  the danda percentage to apply
     * @return the calculated danda weight, scaled per billing config
     */
    BigDecimal calculateDandaWeight(BigDecimal baseNetWeight, BigDecimal dandaPercentage);

    /**
     * Calculate the chargeable weight by adding danda weight and tut wastage to the base net weight.
     *
     * @param baseNetWeight the base net weight
     * @param dandaWeight   the danda weight
     * @param tutWastage    the tut wastage
     * @return the total chargeable weight
     */
    BigDecimal calculateChargeableWeight(BigDecimal baseNetWeight, BigDecimal dandaWeight,
            BigDecimal tutWastage);

    /**
     * Calculate the total amount from chargeable weight and rate per kilogram.
     *
     * @param chargeableWeight the chargeable weight
     * @param ratePerKg        the rate per kilogram
     * @return the total amount, scaled per billing config
     */
    BigDecimal calculateTotalAmount(BigDecimal chargeableWeight, BigDecimal ratePerKg);

    /**
     * Calculate the net amount after subtracting majuri (labour charges) from the total amount.
     *
     * @param totalAmount the total amount
     * @param majuri      the labour charges to subtract
     * @return the net amount, floored at zero
     */
    BigDecimal calculateNetAmount(BigDecimal totalAmount, BigDecimal majuri);

    /**
     * Perform a full bill calculation and return all intermediate and final results.
     *
     * @param grossWeight     the gross weight
     * @param pattiWeight     the patti weight
     * @param boxCount        the number of boxes
     * @param tutWastage      the tut wastage
     * @param ratePerKg       the rate per kilogram
     * @param majuri          the labour charges
     * @param boxWeightKg     the weight per box in kilograms
     * @param dandaPercentage the danda percentage
     * @return a {@link BillCalculationResult} containing all calculated values
     */
    BillCalculationResult calculateBill(BigDecimal grossWeight, BigDecimal pattiWeight,
            int boxCount, BigDecimal tutWastage, BigDecimal ratePerKg, BigDecimal majuri,
            BigDecimal boxWeightKg, BigDecimal dandaPercentage);

    /**
     * Scale a weight value according to the configured weight scale and rounding mode.
     *
     * @param value the weight value to scale
     * @return the scaled weight value
     */
    BigDecimal scaleWeight(BigDecimal value);

    /**
     * Scale a monetary value according to the configured money scale and rounding mode.
     *
     * @param value the monetary value to scale
     * @return the scaled monetary value
     */
    BigDecimal scaleMoney(BigDecimal value);

    /**
     * Holds the result of a complete bill calculation.
     *
     * @param baseNetWeight    the base net weight after subtracting patti and box weights
     * @param dandaWeight      the calculated danda weight
     * @param chargeableWeight the total chargeable weight
     * @param totalAmount      the total amount before majuri deduction
     * @param netAmount        the final net amount after majuri deduction
     */
    record BillCalculationResult(
            BigDecimal baseNetWeight,
            BigDecimal dandaWeight,
            BigDecimal chargeableWeight,
            BigDecimal totalAmount,
            BigDecimal netAmount) {
    }
}
