package com.bananabill.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "system_settings")
public class SystemSettings {

    @Id
    private String id = "GLOBAL_SETTINGS";

    private String shopName = "";
    private String shopAddress = "";
    private String shopMobile = "";

    private BigDecimal defaultMajuri = BigDecimal.ZERO;
    private BigDecimal defaultTutWastage = BigDecimal.ZERO;

    private BigDecimal dandaPercentage = new BigDecimal("0.08");
    private BigDecimal boxWeightKg = new BigDecimal("1.0");

    private String billPrefix = "";
    private String whatsappTemplate = "Namaste, your bill from %s is ready. Total: %s";

    public static SystemSettings defaults() {
        return new SystemSettings();
    }
}
