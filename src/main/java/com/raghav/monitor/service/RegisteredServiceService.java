package com.raghav.monitor.service;

import com.raghav.monitor.common.ConflictException;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.HealthCheckScheduler;
import com.raghav.monitor.service.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegisteredServiceService {

    private final RegisteredServiceRepository serviceRepository;
    private final HealthCheckScheduler healthCheckScheduler;

    public List<ServiceResponse> listAll() {
        return serviceRepository.findAll().stream()
                .map(ServiceResponse::from)
                .toList();
    }

    public ServiceResponse getById(Long id) {
        return ServiceResponse.from(findOrThrow(id));
    }

    @Transactional
    public ServiceResponse register(RegisterServiceRequest request) {
        if (serviceRepository.existsByNameAndActiveTrue(request.name())) {
            throw new ConflictException("An active service named '" + request.name() + "' already exists");
        }

        RegisteredService entity = new RegisteredService();
        entity.setName(request.name());
        entity.setBaseUrl(request.baseUrl());
        entity.setOwnerEmail(request.ownerEmail());

        RegisteredService saved = serviceRepository.save(entity);

        if (request.monitoringConfig() != null) {
            MonitoringConfig config = buildConfig(request.monitoringConfig(), saved);
            saved.setMonitoringConfig(config);
            saved = serviceRepository.save(saved);
            healthCheckScheduler.schedule(saved.getMonitoringConfig());
        }

        return ServiceResponse.from(saved);
    }

    @Transactional
    public ServiceResponse update(Long id, UpdateServiceRequest request) {
        RegisteredService entity = findOrThrow(id);

        if (request.name() != null) entity.setName(request.name());
        if (request.baseUrl() != null) entity.setBaseUrl(request.baseUrl());
        if (request.ownerEmail() != null) entity.setOwnerEmail(request.ownerEmail());
        if (request.active() != null) entity.setActive(request.active());

        return ServiceResponse.from(serviceRepository.save(entity));
    }

    @Transactional
    public void deregister(Long id) {
        RegisteredService entity = findOrThrow(id);
        entity.setActive(false);
        serviceRepository.save(entity);
    }

    private RegisteredService findOrThrow(Long id) {
        return serviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Service", id));
    }

    private MonitoringConfig buildConfig(MonitoringConfigRequest request, RegisteredService service) {
        MonitoringConfig config = new MonitoringConfig();
        config.setRegisteredService(service);
        config.setCronExpr(request.cronExpr());
        config.setTimeoutMs(request.resolvedTimeoutMs());
        config.setExpectedStatusCode(request.resolvedExpectedStatusCode());
        config.setAlertEmail(request.alertEmail());
        config.setMinUptimePct(request.resolvedMinUptimePct());
        return config;
    }
}
