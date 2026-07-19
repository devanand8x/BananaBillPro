package com.bananabill.common.service;

import com.bananabill.common.model.Bill;
import com.bananabill.common.model.PaymentHistory;
import com.bananabill.common.model.PaymentStatus;

import java.math.BigDecimal;
import java.util.List;

/**
 * Payment Service Interface — Defines the contract for payment operations.
 */
public interface IPaymentService {

    Bill recordPayment(String billId, BigDecimal amount);

    Bill markAsPaid(String billId);

    Bill updatePaymentStatus(String billId, PaymentStatus status, BigDecimal paidAmount);

    List<PaymentHistory> getPaymentHistory(String billId);
}
