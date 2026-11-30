package com.restogest.backend.sync.security;

import com.restogest.backend.sync.config.SyncProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.SmartInitializingSingleton;

@Configuration
@Profile("cloud-replica")
public class SyncSecurityConfiguration {
    @Bean
    SmartInitializingSingleton validateSyncToken(SyncProperties properties) {
        return () -> {
            if (properties.token() == null || properties.token().length() < 32) {
                throw new IllegalStateException(
                    "RESTOGEST_SYNC_TOKEN doit contenir au moins 32 caractères en profil cloud-replica");
            }
        };
    }

    @Bean
    SyncTokenAuthenticationFilter syncTokenAuthenticationFilter(SyncProperties properties) {
        return new SyncTokenAuthenticationFilter(properties);
    }

    @Bean
    CloudReplicaBoundaryFilter cloudReplicaBoundaryFilter() {
        return new CloudReplicaBoundaryFilter();
    }

    @Bean
    FilterRegistrationBean<SyncTokenAuthenticationFilter> syncTokenFilterRegistration(
        SyncTokenAuthenticationFilter filter) {
        FilterRegistrationBean<SyncTokenAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    FilterRegistrationBean<CloudReplicaBoundaryFilter> cloudBoundaryFilterRegistration(
        CloudReplicaBoundaryFilter filter) {
        FilterRegistrationBean<CloudReplicaBoundaryFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
