package com.bananabill.common.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "month_index")
@CompoundIndex(name = "idx_year_month", def = "{'year': -1, 'month': -1}", unique = true)
public class MonthIndex {
    public MonthIndex(String id, int year, int month) {
        this.id = id;
        this.year = year;
        this.month = month;
        this.billCount = 0;
    }
    @Id
    private String id;
    private int year;
    private int month;
    private long billCount;
}
