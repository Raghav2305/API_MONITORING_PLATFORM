package com.raghav.monitor.service;

import com.raghav.monitor.auth.Role;
import com.raghav.monitor.auth.User;
import com.raghav.monitor.auth.UserRepository;
import com.raghav.monitor.common.ConflictException;
import com.raghav.monitor.common.ResourceNotFoundException;
import com.raghav.monitor.engine.ScheduleChanged;
import org.springframework.context.ApplicationEventPublisher;
import com.raghav.monitor.service.dto.RegisterServiceRequest;
import com.raghav.monitor.service.dto.ServiceResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.AfterEach;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RegisteredServiceServiceTest {

    @Mock RegisteredServiceRepository serviceRepository;
    @Mock UserRepository userRepository;
    @Mock ApplicationEventPublisher events;

    RegisteredServiceService registeredServiceService;

    private User adminUser;

    @BeforeEach
    void setUpSecurityContext() {
        registeredServiceService = new RegisteredServiceService(serviceRepository,
                new ServiceAccess(serviceRepository, userRepository), events);
        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setUsername("admin");
        adminUser.setRole(Role.ADMIN);

        var auth = new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        SecurityContextHolder.getContext().setAuthentication(auth);

        when(userRepository.findByUsername("admin")).thenReturn(Optional.of(adminUser));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void register_savesService_whenNameIsUnique() {
        when(serviceRepository.existsByNameAndActiveTrue("my-service")).thenReturn(false);

        RegisteredService saved = new RegisteredService();
        saved.setId(1L);
        saved.setName("my-service");
        saved.setBaseUrl("http://example.com");
        when(serviceRepository.save(any())).thenReturn(saved);

        ServiceResponse response = registeredServiceService.register(
                new RegisterServiceRequest("my-service", "http://example.com", "owner@test.com", null));

        assertThat(response.name()).isEqualTo("my-service");
        verify(serviceRepository).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void register_throwsConflict_whenNameAlreadyExists() {
        when(serviceRepository.existsByNameAndActiveTrue("duplicate")).thenReturn(true);

        assertThatThrownBy(() -> registeredServiceService.register(
                new RegisterServiceRequest("duplicate", "http://example.com", null, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("duplicate");
    }

    @Test
    void listAll_returnsAllServices() {
        RegisteredService s1 = new RegisteredService();
        s1.setId(1L); s1.setName("s1"); s1.setBaseUrl("http://s1.com");
        RegisteredService s2 = new RegisteredService();
        s2.setId(2L); s2.setName("s2"); s2.setBaseUrl("http://s2.com");

        when(serviceRepository.findAllByOrderByIdAsc()).thenReturn(List.of(s1, s2));

        List<ServiceResponse> result = registeredServiceService.listAll();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(ServiceResponse::name).containsExactly("s1", "s2");
    }

    @Test
    void getById_throwsNotFound_whenServiceDoesNotExist() {
        when(serviceRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> registeredServiceService.getById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void deregister_setsActiveToFalse() {
        RegisteredService entity = new RegisteredService();
        entity.setId(1L);
        entity.setActive(true);
        when(serviceRepository.findById(1L)).thenReturn(Optional.of(entity));
        when(serviceRepository.save(any())).thenReturn(entity);

        registeredServiceService.deregister(1L);

        ArgumentCaptor<RegisteredService> captor = ArgumentCaptor.forClass(RegisteredService.class);
        verify(serviceRepository).save(captor.capture());
        assertThat(captor.getValue().isActive()).isFalse();
        verify(events).publishEvent(new ScheduleChanged(1L));
    }
}
