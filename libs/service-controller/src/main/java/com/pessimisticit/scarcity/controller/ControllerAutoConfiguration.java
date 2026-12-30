package com.pessimisticit.scarcity.controller;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

/**
 * A service controller (libs/service-controller): the draws and the weighted {@link Choice}s every
 * intelligence service shares, and the endpoint world asks for each turn.
 */
@AutoConfiguration
@EnableConfigurationProperties(CommonProperties.class)
@Import({ControllerConfig.class, Chooser.class, EndpointConfiguration.class})
public class ControllerAutoConfiguration {
}
