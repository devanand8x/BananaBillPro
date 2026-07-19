package com.bananabill.common.service;

import com.bananabill.common.model.SystemSettings;

public interface ISystemSettingsService {
    SystemSettings getSettings();
    SystemSettings updateSettings(SystemSettings settings);
}
