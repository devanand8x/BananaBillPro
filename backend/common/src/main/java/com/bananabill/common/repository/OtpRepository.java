package com.bananabill.common.repository;

import com.bananabill.common.model.Otp;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface OtpRepository extends MongoRepository<Otp, String> {
    Optional<Otp> findFirstByMobileNumberAndActionOrderByExpiryDesc(String mobileNumber, String action);
}
