package com.bananabill.common.service;

import com.bananabill.common.config.CacheConfig;
import com.bananabill.common.model.SystemSettings;
import com.bananabill.common.repository.SystemSettingsRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SystemSettingsService implements ISystemSettingsService {

    private final SystemSettingsRepository repository;

    @Cacheable(value = CacheConfig.SETTINGS_CACHE)
    public SystemSettings getSettings() {
        return repository.findById("GLOBAL_SETTINGS")
                .orElseGet(SystemSettings::defaults);
    }

    @CacheEvict(value = CacheConfig.SETTINGS_CACHE, allEntries = true)
    public SystemSettings updateSettings(SystemSettings settings) {
        settings.setId("GLOBAL_SETTINGS"); // Force singleton
        return repository.save(settings);
    }
}
