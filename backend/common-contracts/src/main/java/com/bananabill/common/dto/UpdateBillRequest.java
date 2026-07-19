package com.bananabill.common.dto;

import com.bananabill.common.security.Sanitized;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request DTO for updating an existing bill.
 *
 * <p>Unlike {@link CreateBillRequest}, this DTO excludes immutable fields
 * like {@code farmerId} which must not change after bill creation.
 * This prevents mass-assignment vulnerabilities where a client could
 * overwrite the farmer reference on an existing bill.</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateBillRequest {

    // farmerId intentionally excluded — cannot change after bill creation

    @Size(max = 20, message = "Vehicle number must be at most 20 characters")
    @Sanitized(message = "Vehicle number contains invalid characters")
    private String vehicleNumber;

    @NotNull(message = "Gross weight is required")
    @DecimalMin(value = "0.01", message = "Gross weight must be greater than 0")
    @DecimalMax(value = "99999.99", message = "Gross weight is too large")
    private BigDecimal grossWeight;

    @DecimalMin(value = "0", message = "Patti weight cannot be negative")
    private BigDecimal pattiWeight = BigDecimal.ZERO;

    @Min(value = 0, message = "Box count cannot be negative")
    @Max(value = 9999, message = "Box count is too large")
    private Integer boxCount = 0;

    @DecimalMin(value = "0", message = "Tut wastage cannot be negative")
    private BigDecimal tutWastage = BigDecimal.ZERO;

    @NotNull(message = "Rate per kg is required")
    @DecimalMin(value = "0.01", message = "Rate must be greater than 0")
    @DecimalMax(value = "9999.99", message = "Rate is too large")
    private BigDecimal ratePerKg;

    @DecimalMin(value = "0", message = "Majuri cannot be negative")
    private BigDecimal majuri = BigDecimal.ZERO;

    @DecimalMin(value = "0", message = "Danda percentage cannot be negative")
    private BigDecimal dandaPercentage;

    @DecimalMin(value = "0", message = "Box weight cannot be negative")
    private BigDecimal boxWeightKg;

    @Size(max = 600, message = "Remark must be at most 600 characters")
    @Sanitized(message = "Remark contains invalid characters or HTML")
    private String remark;
}
