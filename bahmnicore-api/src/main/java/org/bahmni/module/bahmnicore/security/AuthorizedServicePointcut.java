package org.bahmni.module.bahmnicore.security;

import org.openmrs.annotation.Authorized;
import org.springframework.aop.ClassFilter;
import org.springframework.aop.framework.Advised;
import org.springframework.aop.support.AopUtils;
import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/**
 * Selects component-scanned services (@Service/@Component) that declare {@link Authorized} methods, so that
 * OpenMRS' AuthorizationAdvice is applied to them without a hand-written proxy bean per service.
 * <p>
 * Beans already wrapped by a proxy (e.g. TransactionProxyFactoryBean services declared in
 * moduleApplicationContext.xml) and the plain target beans behind them are not component-scanned, so they are
 * left alone and are never advised twice.
 */
public class AuthorizedServicePointcut extends StaticMethodMatcherPointcut {

    public AuthorizedServicePointcut() {
        setClassFilter(new ClassFilter() {
            @Override
            public boolean matches(Class<?> clazz) {
                return AnnotatedElementUtils.hasAnnotation(clazz, Component.class)
                        && !Advised.class.isAssignableFrom(clazz);
            }
        });
    }

    @Override
    public boolean matches(Method method, Class<?> targetClass) {
        if (AnnotatedElementUtils.hasAnnotation(method, Authorized.class)) {
            return true;
        }
        return targetClass != null
                && AnnotatedElementUtils.hasAnnotation(AopUtils.getMostSpecificMethod(method, targetClass), Authorized.class);
    }
}
