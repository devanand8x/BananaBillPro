package com.bananabill.common.service;

import com.bananabill.common.model.Bill;
import com.bananabill.common.security.UrlValidator;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.rest.api.v2010.account.MessageCreator;
import com.twilio.type.PhoneNumber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.util.Arrays;


@Service
public class WhatsAppService implements IWhatsAppService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppService.class);

    @Value("${twilio.account.sid:}")
    private String accountSid;

    @Value("${twilio.auth.token:}")
    private String authToken;

    @Value("${twilio.whatsapp.from:}")
    private String fromNumber;

    @PostConstruct
    public void init() {
        if (!accountSid.isBlank() && !authToken.isBlank()) {
            Twilio.init(accountSid, authToken);
            log.info("Twilio WhatsApp service initialized");
        } else {
            log.warn("Twilio credentials not configured - WhatsApp disabled");
        }
    }

    public void sendBillToFarmer(Bill bill, String imageUrl) {
        if (accountSid.isBlank())
            return;
        try {
            String toNumber = formatPhoneNumber(bill.getFarmer().getMobileNumber());
            String messageText = String.format(
                    "🍌 *Banana Bill*\n\n📋 Bill No: %s\n👤 Name: %s\n💰 Net Amount: ₹%,.0f\n\nThank you!",
                    bill.getBillNumber(), bill.getFarmer().getName(), bill.getNetAmount().doubleValue());

            String publicImageUrl = UrlValidator.validateImageUrl(imageUrl);

            MessageCreator creator = Message.creator(new PhoneNumber(toNumber), new PhoneNumber(fromNumber),
                    messageText);
            if (publicImageUrl != null) {
                creator.setMediaUrl(Arrays.asList(URI.create(publicImageUrl)));
            }
            creator.create();
            log.info("WhatsApp bill sent. Bill: {}", bill.getBillNumber());
        } catch (Exception e) {
            log.error("Failed to send WhatsApp bill: {}", e.getMessage());
        }
    }

    public void sendTextMessage(String mobileNumber, String messageText) {
        if (accountSid.isBlank())
            return;
        try {
            Message.creator(new PhoneNumber(formatPhoneNumber(mobileNumber)), new PhoneNumber(fromNumber), messageText)
                    .create();
        } catch (Exception e) {
            log.error("Failed to send WhatsApp text: {}", e.getMessage());
        }
    }

    public void sendStatementToFarmer(String mobileNumber, String farmerName, int billCount, double totalAmount,
            String imageUrl) {
        if (accountSid.isBlank())
            return;
        try {
            String validatedUrl = UrlValidator.validateImageUrl(imageUrl);
            String messageText = String.format(
                    "🍌 *Bill Statement*\n\n👤 Farmer: %s\n📋 Total Bills: %d\n💰 Total Amount: ₹%,.0f\n\nThank you!",
                    farmerName, billCount, totalAmount);

            Message.creator(new PhoneNumber(formatPhoneNumber(mobileNumber)), new PhoneNumber(fromNumber), messageText)
                    .setMediaUrl(Arrays.asList(URI.create(validatedUrl)))
                    .create();
        } catch (Exception e) {
            log.error("Failed to send WhatsApp statement: {}", e.getMessage());
        }
    }

    public void sendPaymentConfirmation(Bill bill) {
        if (accountSid.isBlank())
            return;
        try {
            String messageText = String.format(
                    "✅ *Payment Done!*\n\nDear %s,\n\n📋 Bill No: %s\n💰 Amount Paid: ₹%,.0f\n\nThank you!",
                    bill.getFarmer().getName(), bill.getBillNumber(), bill.getNetAmount().doubleValue());

            Message.creator(new PhoneNumber(formatPhoneNumber(bill.getFarmer().getMobileNumber())),
                    new PhoneNumber(fromNumber), messageText).create();
        } catch (Exception e) {
            log.error("Failed to send payment confirmation: {}", e.getMessage());
        }
    }

    private String formatPhoneNumber(String mobile) {
        String cleanMobile = mobile.replaceAll("\\D", "");
        return cleanMobile.startsWith("91") ? "whatsapp:+" + cleanMobile : "whatsapp:+91" + cleanMobile;
    }
}
