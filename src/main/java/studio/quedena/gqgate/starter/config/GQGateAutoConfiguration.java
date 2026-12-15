package studio.quedena.gqgate.starter.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import studio.quedena.gqgate.starter.console.*;
import studio.quedena.gqgate.starter.security.GQGateSecurityConfiguration;

/** Registers the GQ Gate STANDARD contract v2 provider side: security chain, capabilities and console. */
@AutoConfiguration(after = JacksonAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(GQGateProperties.class)
@Import({GQGateSecurityConfiguration.class, GQGateCapabilitiesController.class, GQGateConsoleController.class,
        GQGateConsoleControllerAdvice.class})
public class GQGateAutoConfiguration {

    @Bean
    public static GQGateConsoleRegistry gqgateConsoleRegistry(ListableBeanFactory beanFactory) {
        return new GQGateConsoleRegistry(beanFactory);
    }

    @Bean
    public GQGateConsoleService gqgateConsoleService(GQGateConsoleRegistry registry, ObjectMapper mapper,
                                                     ObjectProvider<jakarta.validation.Validator> validator) {
        return new GQGateConsoleService(registry, mapper, validator);
    }
}
