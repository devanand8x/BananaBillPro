package com.bananabill.common.service;

import com.bananabill.common.model.RefreshToken;

import java.util.Map;
import java.util.Optional;

/**
 * Refresh Token Service Interface — Defines the contract for refresh token lifecycle.
 */
public interface IRefreshTokenService {

    RefreshToken createRefreshToken(String userId, String mobileNumber);

    Optional<RefreshToken> findByToken(String token);

    RefreshToken verifyRefreshToken(String token);

    Map<String, String> refreshTokens(String refreshTokenString);

    void revokeToken(String token);

    void revokeAllUserTokens(String userId);

    long getActiveSessionCount(String userId);
}
