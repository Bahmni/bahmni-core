package org.bahmni.module.bahmnicore.security;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.AbstractBeanDefinition;

/**
 * Marks the {@code authorizedServiceAdvisor} bean as an infrastructure advisor.
 * <p>
 * OpenMRS 2.8.x registers an {@code InfrastructureAdvisorAutoProxyCreator} (through
 * {@code tx:annotation-driven}) instead of the {@code DefaultAdvisorAutoProxyCreator} used by older
 * versions. The infrastructure creator only considers advisors whose bean definition role is
 * {@link BeanDefinition#ROLE_INFRASTRUCTURE}, but Spring's XML schema has no {@code role} attribute
 * on {@code <bean>}, so the role has to be set on the definition programmatically.
 */
public class InfrastructureAdvisorRolePostProcessor implements BeanFactoryPostProcessor {

    private static final String AUTHORIZED_SERVICE_ADVISOR = "authorizedServiceAdvisor";

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        if (!beanFactory.containsBeanDefinition(AUTHORIZED_SERVICE_ADVISOR)) {
            return;
        }
        BeanDefinition definition = beanFactory.getBeanDefinition(AUTHORIZED_SERVICE_ADVISOR);
        if (definition instanceof AbstractBeanDefinition) {
            ((AbstractBeanDefinition) definition).setRole(BeanDefinition.ROLE_INFRASTRUCTURE);
        }
    }
}
