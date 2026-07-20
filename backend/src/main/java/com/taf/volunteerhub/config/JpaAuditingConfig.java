package com.taf.volunteerhub.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Switches on the auditing listener that fills @CreatedDate / @LastModifiedDate.
 * Later, when security is in place, this is also where an AuditorAware bean
 * will live so @CreatedBy can capture the acting user automatically.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
    
}
