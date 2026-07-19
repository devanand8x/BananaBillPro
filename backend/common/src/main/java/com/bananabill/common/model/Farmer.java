package com.bananabill.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "farmers")
public class Farmer {

    @Id
    private String id;

    @Indexed(unique = true, name = "idx_farmer_mobile_unique")
    private String mobileNumber;

    private String name;

    private String address;

    private String createdBy;

    /** false = soft-deleted; bills remain for audit history */
    private boolean active = true;

    /** Set when active = false */
    private Instant deletedAt;

    /** Who deleted this farmer */
    private String deletedBy;

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;
}
