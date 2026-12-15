package studio.quedena.gqgate.starter.config;

import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Configuration;
import studio.quedena.gqgate.starter.roles.GQGateRoleDirectory;
import studio.quedena.gqgate.starter.roles.GQGateRolesController;
import studio.quedena.gqgate.starter.console.*;
import studio.quedena.gqgate.starter.security.GQGateSecurityConfiguration;

/** Registers the GQ Gate STANDARD contract v2 provider side: security chain, capabilities and console. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(GQGateProperties.class)
@Import({GQGateSecurityConfiguration.class, GQGateCapabilitiesController.class, GQGateConsoleController.class,
        GQGateConsoleControllerAdvice.class})
public class GQGateAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnBean(GQGateRoleDirectory.class)
    @Import(GQGateRolesController.class)
    static class RoleRoutesConfiguration {
    }

    @Bean
    public static GQGateConsoleRegistry gqgateConsoleRegistry(ListableBeanFactory beanFactory) {
        return new GQGateConsoleRegistry(beanFactory);
    }

    @Bean
    public GQGateConsoleService gqgateConsoleService(GQGateConsoleRegistry registry,
                                                     ObjectProvider<jakarta.validation.Validator> validator) {
        return new GQGateConsoleService(registry, validator);
    }
}
