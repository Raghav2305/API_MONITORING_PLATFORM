package com.raghav.monitor.service;

import com.raghav.monitor.common.ConflictException;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.service.dto.MonitoringConfigRequest;
import com.raghav.monitor.service.dto.MonitoringConfigResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MonitoringConfigService {

    private final MonitoringConfigRepository configRepository;
    private final RegisteredServiceRepository serviceRepository;

    public MonitoringConfigResponse getByServiceId(Long serviceId) {
        return MonitoringConfigResponse.from(findOrThrow(serviceId));
    }

    @Transactional
    public MonitoringConfigResponse create(Long serviceId, MonitoringConfigRequest request) {
        RegisteredService service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service", serviceId));

        if (configRepository.existsByRegisteredServiceId(serviceId)) {
            throw new ConflictException("Monitoring config already exists for service " + serviceId + ". Use PUT to update it.");
        }

        MonitoringConfig config = new MonitoringConfig();
        config.setRegisteredService(service);
        applyRequest(config, request);

        return MonitoringConfigResponse.from(configRepository.save(config));
    }

    @Transactional
    public MonitoringConfigResponse update(Long serviceId, MonitoringConfigRequest request) {
        MonitoringConfig config = findOrThrow(serviceId);
        applyRequest(config, request);
        return MonitoringConfigResponse.from(configRepository.save(config));
    }

    @Transactional
    public void delete(Long serviceId) {
        MonitoringConfig config = findOrThrow(serviceId);
        configRepository.delete(config);
    }

    private MonitoringConfig findOrThrow(Long serviceId) {
        return configRepository.findByRegisteredServiceId(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Monitoring config not found for service id: " + serviceId));
    }

    private void applyRequest(MonitoringConfig config, MonitoringConfigRequest request) {
        config.setCronExpr(request.cronExpr());
        config.setTimeoutMs(request.resolvedTimeoutMs());
        config.setExpectedStatusCode(request.resolvedExpectedStatusCode());
        config.setAlertEmail(request.alertEmail());
    }
}
