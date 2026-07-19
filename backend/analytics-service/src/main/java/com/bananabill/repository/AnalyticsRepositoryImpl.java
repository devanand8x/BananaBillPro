package com.bananabill.repository;

import com.bananabill.common.model.PaymentStatus;

import com.bananabill.common.model.Farmer;

import com.bananabill.common.dto.analytics.FarmerRankingDTO;
import com.bananabill.common.dto.analytics.PaymentAgingDTO;
import com.bananabill.common.dto.analytics.RevenueTrendDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class AnalyticsRepositoryImpl implements AnalyticsRepository {

    private final MongoTemplate mongoTemplate;

    @Override
    public List<RevenueTrendDTO> getRevenueTrend(LocalDateTime start, LocalDateTime end, String interval) {
        String format = interval.equalsIgnoreCase("day") ? "%Y-%m-%d" : "%Y-%m";

        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("createdAt").gte(start).lte(end)),
                Aggregation.project()
                        .and("netAmount").as("netAmount")
                        .and("finalNetWeight").as("finalNetWeight")
                        .and(DateOperators.dateOf("createdAt").toString(format)).as("period"),
                Aggregation.group("period")
                        .sum("netAmount").as("totalRevenue")
                        .count().as("billCount")
                        .sum("finalNetWeight").as("totalWeight"),
                Aggregation.project("totalRevenue", "billCount", "totalWeight")
                        .and("_id").as("period"),
                Aggregation.sort(Sort.Direction.ASC, "period"));

        return mongoTemplate.aggregate(aggregation, "bills", RevenueTrendDTO.class).getMappedResults();
    }

    @Override
    public List<FarmerRankingDTO> getTopFarmers(LocalDateTime start, LocalDateTime end, int limit) {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("createdAt").gte(start).lte(end)),
                Aggregation.group("farmerId")
                        .first("farmer.name").as("farmerName")
                        .sum("netAmount").as("totalAmount")
                        .sum("finalNetWeight").as("totalWeight")
                        .count().as("billCount"),
                Aggregation.sort(Sort.Direction.DESC, "totalAmount"),
                Aggregation.limit(limit),
                Aggregation.project("farmerName", "totalAmount", "totalWeight", "billCount")
                        .and("_id").as("farmerId"));

        return mongoTemplate.aggregate(aggregation, "bills", FarmerRankingDTO.class).getMappedResults();
    }

    @Override
    public List<PaymentAgingDTO> getPaymentAging() {
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("paymentStatus").ne("PAID")),
                Aggregation.project("paymentStatus", "netAmount")
                        .and(ArithmeticOperators.Divide.valueOf(
                                ArithmeticOperators.Subtract.valueOf(new java.util.Date().getTime()).subtract("createdAt")
                        ).divideBy(1000 * 60 * 60 * 24)).as("daysOutstanding"),
                Aggregation.group("paymentStatus")
                        .sum("netAmount").as("totalAmount")
                        .count().as("count")
                        .avg("daysOutstanding").as("averageDaysOutstanding"),
                Aggregation.project("totalAmount", "count", "averageDaysOutstanding")
                        .and("_id").as("status"));

        return mongoTemplate.aggregate(aggregation, "bills", PaymentAgingDTO.class).getMappedResults();
    }
}
