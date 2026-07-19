package com.bananabill.common.service;

import java.util.Optional;

/**
 * OTP Service Interface — Defines the contract for one-time password operations.
 */
public interface IOtpService {

    boolean sendOtp(String mobile, String action) throws Exception;

    Optional<String> verifyOtp(String mobile, String otpProvided, String action);
}
