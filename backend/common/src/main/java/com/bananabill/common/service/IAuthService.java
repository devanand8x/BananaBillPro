package com.bananabill.common.service;

import com.bananabill.common.dto.LoginRequest;
import com.bananabill.common.dto.RegisterRequest;
import com.bananabill.common.dto.TokenResponse;
import com.bananabill.common.dto.UserDTO;

/**
 * Authentication Service Interface — Defines the contract for user authentication.
 */
public interface IAuthService {

    TokenResponse register(RegisterRequest request);

    TokenResponse login(LoginRequest request);

    UserDTO getUserByMobile(String mobile);

    void updatePasswordByMobile(String mobile, String newPassword);

    void logout(String refreshToken);

    void logoutAll(String userId);
}
