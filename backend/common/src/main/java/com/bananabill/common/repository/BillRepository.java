package com.bananabill.common.repository;

import com.bananabill.common.model.Bill;
import com.bananabill.common.model.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Bill Repository - Database access layer
 */
@Repository
public interface BillRepository extends MongoRepository<Bill, String> {

    Optional<Bill> findByBillNumber(String billNumber);

    Boolean existsByBillNumber(String billNumber);

    /**
     * Idempotency check for async bill creation events.
     * BillService.createBillAsync stores the event traceId in the remark field
     * as "traceId:<uuid>" so duplicate events can be detected and skipped.
     */
    Boolean existsByRemark(String remark);

    /** Bills belonging to currently active farmers */
    Page<Bill> findByFarmerIdAndFarmerDeletedFalse(String farmerId, Pageable pageable);

    List<Bill> findByFarmerId(String farmerId);

    List<Bill> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    Page<Bill> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end, Pageable pageable);


    Page<Bill> findByFarmerId(String farmerId, Pageable pageable);

    @Query(value = "{}", sort = "{ 'createdAt': -1 }")
    List<Bill> findRecentBills(Pageable pageable);

    @Query(value = "{ 'farmerId': ?0 }", sort = "{ 'createdAt': -1 }")
    List<Bill> findRecentByFarmer(String farmerId, Pageable pageable);

    Page<Bill> findByPaymentStatus(PaymentStatus status, Pageable pageable);

    @Query("{ 'farmerId': ?0, " +
            "$and: [ " +
            "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $gte: ?1 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'createdAt': { $lte: ?2 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?3, null] } }, { 'paymentStatus': ?3 } ] } " +
            "] }")
    List<Bill> findByFarmerFiltered(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, PaymentStatus status,
            Sort sort);

    @Query("{ 'farmerId': ?0, " +
            "$and: [ " +
            "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $gte: ?1 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'createdAt': { $lte: ?2 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?3, null] } }, { 'paymentStatus': ?3 } ] } " +
            "] }")
    Page<Bill> findByFarmerFilteredPaged(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, PaymentStatus status,
            Pageable pageable);

    List<Bill> findByCreatedAtBetweenAndPaymentStatus(
            LocalDateTime startDate, LocalDateTime endDate,
            PaymentStatus status, Sort sort);

    List<Bill> findByCreatedAtBetweenOrderByCreatedAtDesc(
            LocalDateTime startDate, LocalDateTime endDate);

    @Query("{ '$or': [ { 'paymentStatus': null }, { 'paymentStatus': 'UNPAID' } ] }")
    List<Bill> findUnpaidBills(Sort sort);

    @Query("{ '$or': [ { 'paymentStatus': null }, { 'paymentStatus': 'UNPAID' } ] }")
    Page<Bill> findUnpaidBillsPaged(Pageable pageable);

    List<Bill> findByDueDateBeforeAndPaymentStatusNot(
            LocalDateTime dueDate, PaymentStatus status);

    Page<Bill> findByDueDateBeforeAndPaymentStatusNot(
            LocalDateTime dueDate, PaymentStatus status, Pageable pageable);

    Long countByCreatedAtAfter(LocalDateTime dateTime);

    Long countByPaymentStatus(PaymentStatus status);

    @Query(value = "{ '$or': [ { 'paymentStatus': null }, { 'paymentStatus': 'UNPAID' } ] }", count = true)
    Long countUnpaidBills();

    Long countByFarmerId(String farmerId);

    Long countByFarmerIdAndPaymentStatus(String farmerId, PaymentStatus status);

    Long countByCreatedAtBetween(LocalDateTime startDate, LocalDateTime endDate);

    @Aggregation(pipeline = {
            "{ $match: { 'farmerId': ?0, " +
                    "$and: [ " +
                    "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $gte: ?1 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'createdAt': { $lte: ?2 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?3, null] } }, { 'paymentStatus': ?3 } ] } " +
                    "] } }",
            "{ $group: { _id: null, " +
                    "totalAmount: { $sum: { $toDouble: '$netAmount' } }, " +
                    "totalWeight: { $sum: { $toDouble: '$finalNetWeight' } }, " +
                    "count: { $sum: 1 } } }"
    })
    Optional<FarmerStatsResult> getFarmerStats(String farmerId, LocalDateTime startDate,
            LocalDateTime endDate, PaymentStatus status);

    @Aggregation(pipeline = {
            "{ $match: { " +
                    "$and: [ " +
                    "  { $or: [ { $expr: { $eq: [?0, null] } }, { 'createdAt': { $gte: ?0 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $lte: ?1 } } ] } "
                    +
                    "] } }",
            "{ $group: { _id: null, " +
                    "totalAmount: { $sum: { $toDouble: '$netAmount' } }, " +
                    "totalWeight: { $sum: { $toDouble: '$finalNetWeight' } }, " +
                    "averageAmount: { $avg: { $toDouble: '$netAmount' } }, " +
                    "count: { $sum: 1 } } }"
    })
    Optional<RangeStatsResult> getRangeStats(LocalDateTime startDate, LocalDateTime endDate);

    @Aggregation(pipeline = {
            "{ $match: { " +
                    "$and: [ " +
                    "  { $or: [ { $expr: { $eq: [?0, null] } }, { 'createdAt': { $gte: ?0 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $lte: ?1 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'paymentStatus': ?2 } ] } " +
                    "] } }",
            "{ $group: { _id: null, " +
                    "totalAmount: { $sum: { $toDouble: '$netAmount' } }, " +
                    "totalWeight: { $sum: { $toDouble: '$finalNetWeight' } }, " +
                    "count: { $sum: 1 } } }"
    })
    Optional<FarmerStatsResult> getGlobalStats(LocalDateTime startDate,
            LocalDateTime endDate, PaymentStatus status);

    @Aggregation(pipeline = {
            "{ $match: { " +
                    "$and: [ " +
                    "  { $or: [ { $expr: { $eq: [?0, null] } }, { 'createdAt': { $gte: ?0 } } ] }, "
                    +
                    "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $lte: ?1 } } ] } "
                    +
                    "] } }",
            "{ $group: { " +
                    "_id: '$farmerId', " +
                    "farmerName: { $first: '$farmer.name' }, " +
                    "mobileNumber: { $first: '$farmer.mobileNumber' }, " +
                    "billCount: { $sum: 1 }, " +
                    "totalAmount: { $sum: { $toDouble: '$netAmount' } }, " +
                    "totalWeight: { $sum: { $toDouble: '$finalNetWeight' } } " +
                    "} }",
            "{ $sort: { totalAmount: -1 } }"
    })
    List<FarmerBreakdownResult> getFarmerBreakdown(LocalDateTime startDate, LocalDateTime endDate);

    @Aggregation(pipeline = {
            "{ $project: { year: { $year: '$createdAt' }, month: { $month: '$createdAt' } } }",
            "{ $group: { _id: { year: '$year', month: '$month' } } }",
            "{ $sort: { '_id.year': -1, '_id.month': -1 } }"
    })
    List<MonthInfoResult> getAvailableMonthsAggregation();

    class FarmerBreakdownResult {
        public String _id;
        public String farmerName;
        public String mobileNumber;
        public Long billCount;
        public BigDecimal totalAmount;
        public BigDecimal totalWeight;
    }

    class MonthInfoResult {
        public MonthYear _id;

        public static class MonthYear {
            public int year;
            public int month;
        }
    }

    class FarmerStatsResult {
        public BigDecimal totalAmount;
        public BigDecimal totalWeight;
        public Long count;
    }

    class RangeStatsResult {
        public BigDecimal totalAmount;
        public BigDecimal totalWeight;
        public BigDecimal averageAmount;
        public Long count;
    }

    @Query("{ $and: [ " +
            "  { $or: [ { $expr: { $eq: [?0, null] } }, { 'createdAt': { $gte: ?0 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $lte: ?1 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'paymentStatus': ?2 } ] } " +
            "] }")
    List<Bill> findByDateRangeFiltered(LocalDateTime startDate, LocalDateTime endDate,
            PaymentStatus status, Sort sort);

    @Query("{ $and: [ " +
            "  { $or: [ { $expr: { $eq: [?0, null] } }, { 'createdAt': { $gte: ?0 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?1, null] } }, { 'createdAt': { $lte: ?1 } } ] }, " +
            "  { $or: [ { $expr: { $eq: [?2, null] } }, { 'paymentStatus': ?2 } ] } " +
            "] }")
    Page<Bill> findByDateRangeFilteredPaged(LocalDateTime startDate, LocalDateTime endDate,
            PaymentStatus status, Pageable pageable);
}
