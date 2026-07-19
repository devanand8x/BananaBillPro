package com.bananabill.common.repository;

import com.bananabill.common.model.MonthIndex;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository for MonthIndex metadata.
 */
@Repository
public interface MonthIndexRepository extends MongoRepository<MonthIndex, String> {
}
