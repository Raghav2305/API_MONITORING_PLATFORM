package com.raghav.monitor.service;

import com.raghav.monitor.auth.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "registered_services")
@Getter
@Setter
@NoArgsConstructor
public class RegisteredService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "base_url", nullable = false)
    private String baseUrl;

    @Column(name = "owner_email", nullable = false)
    private String ownerEmail;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @OneToOne(mappedBy = "registeredService", cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    private MonitoringConfig monitoringConfig;

    @PrePersist
    private void prePersist() {
        createdAt = LocalDateTime.now();
    }
}
