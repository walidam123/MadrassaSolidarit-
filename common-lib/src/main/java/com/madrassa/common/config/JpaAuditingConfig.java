package com.madrassa.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

import java.util.Optional;

/**
 * Configuration d'audit JPA opt-in : les services metier l'activent via
 * {@code @Import(JpaAuditingConfig.class)}.
 * L'auditeur par defaut est "system" ; il sera remplace par l'UUID de l'utilisateur
 * (claim "sub" du JWT) lorsque la securite sera implementee (declarer son propre bean AuditorAware).
 */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "auditorProvider")
public class JpaAuditingConfig {

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean(name = "auditorProvider")
    public AuditorAware<String> auditorProvider() {
        return () -> Optional.of("system");
    }
}
