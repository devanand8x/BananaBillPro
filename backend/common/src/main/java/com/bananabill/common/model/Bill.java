package com.bananabill.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@CompoundIndexes({
        @CompoundIndex(name = "idx_bill_farmer_date", def = "{'farmerId': 1, 'createdAt': -1}"),
        @CompoundIndex(name = "idx_bill_payment_date", def = "{'paymentStatus': 1, 'createdAt': -1}"),
        @CompoundIndex(name = "idx_bill_report_agg", def = "{'createdAt': -1, 'farmerId': 1, 'netAmount': 1, 'finalNetWeight': 1}")
})
@Document(collection = "bills")
public class Bill {

    @Id
    private String id;

    @Version
    private Long version;

    @Indexed(unique = true, name = "idx_bill_number_unique")
    private String billNumber;

    @Indexed(name = "idx_bill_farmer")
    private String farmerId;

    private String vehicleNumber;

    private BigDecimal grossWeight;
    private BigDecimal pattiWeight;
    private Integer boxCount;
    private BigDecimal netWeight;
    private BigDecimal dandaWeight;
    private BigDecimal dandaPercentage;
    private BigDecimal boxWeightKg;
    private BigDecimal tutWastage;
    private BigDecimal finalNetWeight;

    private BigDecimal ratePerKg;
    private BigDecimal totalAmount;
    private BigDecimal majuri;
    private BigDecimal netAmount;

    private String createdBy;

    @Indexed
    @CreatedDate
    private LocalDateTime createdAt;

    private Farmer farmer;

    @Indexed
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private LocalDateTime paymentDate;
    private LocalDateTime dueDate;
    private LocalDateTime lastReminderSent;

    private BigDecimal advanceAmount = BigDecimal.ZERO;

    private String remark;
    private LocalDateTime updatedAt;
    private String updatedBy;

    /**
     * Set to true when the farmer who created this bill is soft-deleted.
     * Bills are never removed — this flag enables UI to show
     * "(Farmer deleted)" in reports while preserving full billing history.
     */
    private boolean farmerDeleted = false;
}
