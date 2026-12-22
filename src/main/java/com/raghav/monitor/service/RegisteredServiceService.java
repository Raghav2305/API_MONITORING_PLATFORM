package com.raghav.monitor.service;

import com.raghav.monitor.auth.Role;
import com.raghav.monitor.auth.User;
import com.raghav.monitor.auth.UserRepository;
import com.raghav.monitor.common.ConflictException;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.ScheduleChanged;
import com.raghav.monitor.service.dto.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RegisteredServiceService {

    private final RegisteredServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;

    public List<ServiceResponse> listAll() {
        User caller = currentUser();
        List<RegisteredService> services = isAdmin(caller)
                ? serviceRepository.findAllByOrderByIdAsc()
                : serviceRepository.findAllByOwnerIdOrderByIdAsc(caller.getId());
        return services.stream().map(ServiceResponse::from).toList();
    }

    public ServiceResponse getById(Long id) {
        return ServiceResponse.from(findOrThrow(id));
    }

    @Transactional
    public ServiceResponse register(RegisterServiceRequest request) {
        User caller = currentUser();

        if (isAdmin(caller)) {
            if (serviceRepository.existsByNameAndActiveTrue(request.name())) {
                throw new ConflictException("An active service named '" + request.name() + "' already exists");
            }
        } else {
            if (serviceRepository.existsByNameAndActiveTrueAndOwnerId(request.name(), caller.getId())) {
                throw new ConflictException("You already have an active service named '" + request.name() + "'");
            }
        }

        RegisteredService entity = new RegisteredService();
        entity.setName(request.name());
        entity.setBaseUrl(request.baseUrl());
        entity.setOwnerEmail(request.ownerEmail());
        entity.setOwner(caller);

        RegisteredService saved = serviceRepository.save(entity);

        if (request.monitoringConfig() != null) {
            MonitoringConfig config = buildConfig(request.monitoringConfig(), saved);
            saved.setMonitoringConfig(config);
            saved = serviceRepository.save(saved);
            events.publishEvent(new ScheduleChanged(saved.getId()));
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

        RegisteredService saved = serviceRepository.save(entity);
        if (request.active() != null || request.baseUrl() != null) {
            events.publishEvent(new ScheduleChanged(id));
        }
        return ServiceResponse.from(saved);
    }

    @Transactional
    public void deregister(Long id) {
        RegisteredService entity = findOrThrow(id);
        entity.setActive(false);
        serviceRepository.save(entity);
        events.publishEvent(new ScheduleChanged(id));
    }

    private RegisteredService findOrThrow(Long id) {
        User caller = currentUser();
        if (isAdmin(caller)) {
            return serviceRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Service", id));
        }
        return serviceRepository.findByIdAndOwnerId(id, caller.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Service", id));
    }

    private User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return userRepository.findByUsername(auth.getName())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private boolean isAdmin(User user) {
        return user.getRole() == Role.ADMIN;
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
