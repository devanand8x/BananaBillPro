package com.bananabill.common.dto.response;

import com.bananabill.common.model.Bill;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardResponse {
    private Long todayBills;
    private Long totalBills;
    private List<Bill> recentBills;
}
