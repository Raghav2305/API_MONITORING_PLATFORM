package com.raghav.monitor.engine;

/** Only the ID crosses the transaction boundary. Reload committed state before scheduling. */
public record ScheduleChanged(Long serviceId) {}
