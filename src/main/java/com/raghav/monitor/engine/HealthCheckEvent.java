package com.raghav.monitor.engine;

import org.springframework.context.ApplicationEvent;

public class HealthCheckEvent extends ApplicationEvent {

    private final Long serviceId;
    private final HealthCheckStatus status;
    private final String alertEmail;

    public HealthCheckEvent(Object source, Long serviceId, HealthCheckStatus status, String alertEmail) {
        super(source);
        this.serviceId = serviceId;
        this.status = status;
        this.alertEmail = alertEmail;
    }

    public Long getServiceId() { return serviceId; }
    public HealthCheckStatus getStatus() { return status; }
    public String getAlertEmail() { return alertEmail; }
}
