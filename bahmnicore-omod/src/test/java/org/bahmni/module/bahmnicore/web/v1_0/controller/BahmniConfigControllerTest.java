package org.bahmni.module.bahmnicore.web.v1_0.controller;

import org.bahmni.module.admin.config.model.BahmniConfig;
import org.bahmni.module.admin.config.service.BahmniConfigService;
import org.junit.Before;
import org.junit.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.when;
import static org.mockito.MockitoAnnotations.initMocks;

public class BahmniConfigControllerTest {

    @Mock
    private BahmniConfigService bahmniConfigService;
    @InjectMocks
    private BahmniConfigController controller;

    @Before
    public void setUp() {
        initMocks(this);
    }

    @Test
    public void shouldReturnNullWhenConfigDoesNotExist() {
        when(bahmniConfigService.get("clinical", "missing.json")).thenReturn(null);

        assertNull(controller.getConfig("clinical", "missing.json"));
    }

    @Test
    public void shouldReturnUnescapedConfigWhenItExists() {
        BahmniConfig bahmniConfig = new BahmniConfig();
        bahmniConfig.setConfig("line1\\nline2");
        when(bahmniConfigService.get("clinical", "app.json")).thenReturn(bahmniConfig);

        assertEquals("line1\nline2", controller.getConfig("clinical", "app.json"));
    }
}
