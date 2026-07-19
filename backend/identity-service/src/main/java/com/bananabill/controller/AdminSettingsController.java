package com.bananabill.controller;

import com.bananabill.common.dto.response.ApiResponse;
import com.bananabill.common.model.SystemSettings;
import com.bananabill.common.service.ISystemSettingsService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminSettingsController {

    private static final Logger logger = LoggerFactory.getLogger(AdminSettingsController.class);
    private final ISystemSettingsService settingsService;

    @GetMapping
    public ResponseEntity<ApiResponse<SystemSettings>> getSettings() {
        logger.debug("Fetching system settings");
        return ResponseEntity.ok(ApiResponse.success(settingsService.getSettings()));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<SystemSettings>> updateSettings(@RequestBody SystemSettings settings) {
        logger.info("Admin updating system settings");
        SystemSettings updated = settingsService.updateSettings(settings);
        return ResponseEntity.ok(ApiResponse.success("Settings updated successfully", updated));
    }
}
