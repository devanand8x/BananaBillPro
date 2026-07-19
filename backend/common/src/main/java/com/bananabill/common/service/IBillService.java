package com.bananabill.common.service;

import com.bananabill.common.dto.CreateBillRequest;
import com.bananabill.common.dto.UpdateBillRequest;
import com.bananabill.common.model.Bill;
import com.bananabill.common.model.PaymentHistory;
import com.bananabill.common.model.PaymentStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Bill Service Interface — Defines the contract for bill operations.
 */
public interface IBillService {

    Bill createBill(CreateBillRequest request);

    Bill updateBill(String id, UpdateBillRequest request);

    void deleteBill(String id);

    Bill recordPayment(String billId, BigDecimal amount);

    Bill markAsPaid(String billId);

    Bill updatePaymentStatus(String billId, PaymentStatus status, BigDecimal paidAmount);

    List<PaymentHistory> getPaymentHistory(String billId);

    Bill getBillById(String id);

    Bill getBillByNumber(String billNumber);

    Page<Bill> getBillsByFarmerMobile(String mobile, Pageable pageable);

    Page<Bill> getUnpaidBills(Pageable pageable);

    Page<Bill> getOverdueBills(Pageable pageable);

    List<Bill> getRecentBills(int limit);

    List<Bill> getRecentBillsByFarmer(String farmerId, int limit);

    Long getTodayBillsCount();

    Long getTotalBillsCount();

    Long getUnpaidCount();

    BigDecimal getTotalUnpaidAmount();

    Page<Bill> getBillsByDateRange(String startDateStr, String endDateStr, Pageable pageable);

    Map<String, Object> getFarmerReport(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, String paymentStatus, Pageable pageable);

    Map<String, Object> searchBillsWithFilters(String mobileNumber, LocalDateTime startDate,
            LocalDateTime endDate, String paymentStatus, Pageable pageable);

    Bill setDueDate(String billId, LocalDateTime dueDate);

    Bill updateLastReminderSent(String billId);
}
