package com.bananabill.service;

import com.bananabill.common.config.CacheConfig;
import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.dto.FarmerRequest;
import com.bananabill.common.event.FarmerDeletedEvent;
import com.bananabill.common.exception.ResourceNotFoundException;
import com.bananabill.common.model.Farmer;
import com.bananabill.common.model.User;
import com.bananabill.common.repository.FarmerRepository;
import com.bananabill.common.service.IFarmerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
public class FarmerService implements IFarmerService {

    private static final Logger log = LoggerFactory.getLogger(FarmerService.class);

    private final FarmerRepository farmerRepository;
    private final RabbitTemplate rabbitTemplate;

    public FarmerService(FarmerRepository farmerRepository, RabbitTemplate rabbitTemplate) {
        this.farmerRepository = farmerRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Cacheable(value = CacheConfig.FARMER_CACHE, key = "#mobile")
    public Farmer findByMobile(String mobile) {
        return farmerRepository.findByMobileNumber(mobile).orElse(null);
    }

    @CacheEvict(value = CacheConfig.FARMER_CACHE, allEntries = true)
    public Farmer upsertFarmer(FarmerRequest request) {
        String cleanMobile = request.mobileNumber().replaceAll("\\D", "");

        User currentUser = (User) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        Farmer farmer = farmerRepository.findByMobileNumber(cleanMobile).orElse(null);

        if (farmer != null) {
            farmer.setName(request.name());
            farmer.setAddress(request.address());
        } else {
            farmer = new Farmer();
            farmer.setMobileNumber(cleanMobile);
            farmer.setName(request.name());
            farmer.setAddress(request.address());
            farmer.setCreatedBy(currentUser.getId());
        }

        return farmerRepository.save(farmer);
    }

    @Cacheable(value = CacheConfig.FARMER_CACHE, key = "#id")
    public Farmer getFarmerById(String id) {
        return farmerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found"));
    }

    @Cacheable(value = CacheConfig.FARMER_CACHE, key = "'allFarmers_' + #pageable.pageNumber + '_' + #pageable.pageSize")
    public Page<Farmer> getAllFarmers(Pageable pageable) {
        return farmerRepository.findAll(pageable);
    }

    /**
     * Soft-delete a farmer and publish farmer.deleted event.
     *
     * Uses soft delete (active = false) rather than hard delete to preserve
     * referential integrity — bills still reference this farmerId and must
     * remain readable for audit/reporting.
     *
     * Publishes {@link FarmerDeletedEvent} so billing-service can mark
     * associated bills as orphaned (farmer no longer active).
     */
    @CacheEvict(value = CacheConfig.FARMER_CACHE, allEntries = true)
    public void deleteFarmer(String farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer not found: " + farmerId));

        User currentUser = (User) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        // Soft delete — preserve billing history integrity
        farmer.setActive(false);
        farmer.setDeletedAt(Instant.now());
        farmer.setDeletedBy(currentUser.getId());
        farmerRepository.save(farmer);
        log.info("Farmer soft-deleted | farmerId={} by userId={}", farmerId, currentUser.getId());

        // Publish event so billing-service marks orphaned bills
        FarmerDeletedEvent event = new FarmerDeletedEvent(
                farmerId,
                farmer.getMobileNumber(),
                currentUser.getId(),
                Instant.now(),
                UUID.randomUUID().toString()
        );
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.EXCHANGE_FARMER,
                RabbitMQConfig.ROUTING_KEY_FARMER_DELETED,
                event
        );
        log.info("farmer.deleted event published | traceId={}", event.getTraceId());
    }
}
