package com.bananabill.common.service;

import com.bananabill.common.model.Counter;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

/**
 * Counter Service for atomic sequence generation.
 *
 * <p>Uses MongoDB's atomic {@code findAndModify} with {@code $inc} to guarantee
 * collision-free sequence numbers even under concurrent bill creation.
 */
@Service
public class CounterService implements ICounterService {

    private static final Logger logger = LoggerFactory.getLogger(CounterService.class);

    /** Prefix for all generated bill numbers. e.g. BB2606xxxxx */
    private static final String BILL_NUMBER_PREFIX   = "BB";

    /** YY + MM date pattern used as part of bill number and sequence key. */
    private static final String DATE_FORMAT_PATTERN  = "yyMM";

    /** Zero-padded 5-digit sequence format — supports up to 99,999 bills/month. */
    private static final String SEQUENCE_FORMAT      = "%05d";

    /** MongoDB counter document ID prefix for bill sequences. */
    private static final String SEQUENCE_NAME_PREFIX = "bill_";

    private final MongoTemplate mongoTemplate;

    public CounterService(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public long getNextSequence(String sequenceName) {
        Query query = new Query(Criteria.where("_id").is(sequenceName));
        Update update = new Update().inc("sequence", 1);
        FindAndModifyOptions options = new FindAndModifyOptions()
                .returnNew(true)
                .upsert(true);

        Counter counter = mongoTemplate.findAndModify(query, update, options, Counter.class);

        return counter != null ? counter.getSequence() : 1;
    }

    @Override
    public String generateBillNumber() {
        try {
            LocalDate now = LocalDate.now();
            String yearMonth = now.format(DateTimeFormatter.ofPattern(DATE_FORMAT_PATTERN));
            String sequenceName = SEQUENCE_NAME_PREFIX + yearMonth;

            long sequence = getNextSequence(sequenceName);

            return BILL_NUMBER_PREFIX + yearMonth + String.format(SEQUENCE_FORMAT, sequence);
        } catch (DataAccessException e) {
            logger.error("MongoDB unavailable for sequence generation", e);
            throw new RuntimeException("Unable to generate bill number. Database unavailable.", e);
        }
    }

    @Override
    public void resetSequence(String sequenceName, long startValue) {
        Query query = new Query(Criteria.where("_id").is(sequenceName));
        Update update = new Update().set("sequence", startValue);
        mongoTemplate.upsert(query, update, Counter.class);
    }
}
