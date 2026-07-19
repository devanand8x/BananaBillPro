package com.bananabill.common.service;

import com.bananabill.common.model.Bill;

public interface IWhatsAppService {
    void sendBillToFarmer(Bill bill, String imageUrl);

    void sendTextMessage(String mobileNumber, String messageText);

    void sendStatementToFarmer(String mobileNumber, String farmerName, int billCount, double totalAmount,
            String imageUrl);

    void sendPaymentConfirmation(Bill bill);
}
