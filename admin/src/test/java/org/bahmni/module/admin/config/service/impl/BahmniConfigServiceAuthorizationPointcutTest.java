package org.bahmni.module.admin.config.service.impl;

import org.bahmni.module.admin.config.model.BahmniConfig;
import org.bahmni.module.admin.config.service.BahmniConfigService;
import org.bahmni.module.bahmnicore.security.AuthorizedServicePointcut;
import org.junit.Test;

import java.lang.reflect.Method;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * bahmni-core-014a: BahmniConfigService is a plain component-scanned service, so its @Authorized annotations only take
 * effect if AuthorizedServicePointcut selects it. These checks fail if the annotation or the pointcut is lost.
 */
public class BahmniConfigServiceAuthorizationPointcutTest {

    private final AuthorizedServicePointcut pointcut = new AuthorizedServicePointcut();

    @Test
    public void shouldSelectTheConfigServiceImplementation() {
        assertTrue(pointcut.getClassFilter().matches(BahmniConfigServiceImpl.class));
    }

    @Test
    public void shouldGuardConfigWrites() throws Exception {
        assertTrue(pointcut.matches(method("save", BahmniConfig.class), BahmniConfigServiceImpl.class));
        assertTrue(pointcut.matches(method("update", BahmniConfig.class), BahmniConfigServiceImpl.class));
    }

    @Test
    public void shouldLeaveConfigReadsUnguarded() throws Exception {
        assertFalse(pointcut.matches(method("get", String.class, String.class), BahmniConfigServiceImpl.class));
        assertFalse(pointcut.matches(method("getAllFor", String.class), BahmniConfigServiceImpl.class));
        assertFalse(pointcut.matches(method("getAll"), BahmniConfigServiceImpl.class));
    }

    private Method method(String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        return BahmniConfigService.class.getMethod(name, parameterTypes);
    }
}
