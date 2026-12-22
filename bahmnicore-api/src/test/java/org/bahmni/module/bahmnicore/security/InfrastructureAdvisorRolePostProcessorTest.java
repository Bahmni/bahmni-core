package org.bahmni.module.bahmnicore.security;

import org.junit.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;

/**
 * Verifies that {@link InfrastructureAdvisorRolePostProcessor} promotes the {@code authorizedServiceAdvisor}
 * bean definition to {@link BeanDefinition#ROLE_INFRASTRUCTURE}, which is what OpenMRS 2.8.x'
 * {@code InfrastructureAdvisorAutoProxyCreator} requires for the advisor to be applied.
 */
public class InfrastructureAdvisorRolePostProcessorTest {

    private static final String AUTHORIZED_SERVICE_ADVISOR = "authorizedServiceAdvisor";

    private final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
    private final InfrastructureAdvisorRolePostProcessor postProcessor = new InfrastructureAdvisorRolePostProcessor();

    @Test
    public void marksAuthorizedServiceAdvisorAsInfrastructure() {
        RootBeanDefinition definition = new RootBeanDefinition(Object.class);
        definition.setRole(BeanDefinition.ROLE_APPLICATION);
        beanFactory.registerBeanDefinition(AUTHORIZED_SERVICE_ADVISOR, definition);

        postProcessor.postProcessBeanFactory(beanFactory);

        assertSame(definition, beanFactory.getBeanDefinition(AUTHORIZED_SERVICE_ADVISOR));
        assertEquals(BeanDefinition.ROLE_INFRASTRUCTURE, definition.getRole());
    }

    @Test
    public void leavesOtherBeanDefinitionsUntouched() {
        RootBeanDefinition definition = new RootBeanDefinition(Object.class);
        beanFactory.registerBeanDefinition("someOtherBean", definition);

        postProcessor.postProcessBeanFactory(beanFactory);

        assertEquals(BeanDefinition.ROLE_APPLICATION, definition.getRole());
    }

    @Test
    public void doesNothingWhenTheAdvisorIsNotDeclared() {
        postProcessor.postProcessBeanFactory(beanFactory);

        assertFalse(beanFactory.containsBeanDefinition(AUTHORIZED_SERVICE_ADVISOR));
        assertEquals(0, beanFactory.getBeanDefinitionCount());
    }

    @Test
    public void doesNothingWhenTheDefinitionIsNotAnAbstractBeanDefinition() {
        BeanDefinition definition = mock(BeanDefinition.class);
        beanFactory.registerBeanDefinition(AUTHORIZED_SERVICE_ADVISOR, definition);

        postProcessor.postProcessBeanFactory(beanFactory);

        assertSame(definition, beanFactory.getBeanDefinition(AUTHORIZED_SERVICE_ADVISOR));
    }
}
