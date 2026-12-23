package com.inmaytide.orbit.message.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * @author inmaytide
 * @since 2023/4/12
 */
@Data
@Component
@ConfigurationProperties(prefix = "application")
public class ApplicationProperties {

    private Integer maximumNumberOfExternalMessageResends = 10;

}
