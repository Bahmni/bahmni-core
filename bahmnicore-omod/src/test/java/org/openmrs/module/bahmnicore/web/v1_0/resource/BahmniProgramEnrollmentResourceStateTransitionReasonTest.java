package org.openmrs.module.bahmnicore.web.v1_0.resource;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.openmrs.Concept;
import org.openmrs.PatientProgram;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;

import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

@RunWith(PowerMockRunner.class)
@SuppressStaticInitializationFor("org.openmrs.module.webservices.rest.web.RestConstants")
public class BahmniProgramEnrollmentResourceStateTransitionReasonTest {

    @After
    public void clearTheReasonLeftOnThisThread() throws Exception {
        reasonHolder().remove();
    }

    @Test
    public void shouldHaveNoCurrentValueSoTheFrameworkAlwaysAppliesTheReason() {
        assertNull(BahmniProgramEnrollmentResource.getStateTransitionReason(new PatientProgram()));
    }

    @Test
    public void shouldKeepTheReasonSentWithTheRequestUntilSaveTakesIt() throws Exception {
        Concept reason = new Concept();

        BahmniProgramEnrollmentResource.setStateTransitionReason(new PatientProgram(), reason);

        assertSame(reason, reasonHolder().get());
    }

    @Test
    public void shouldReplaceTheReasonWhenTheSetterRunsAgainOnTheSameThread() throws Exception {
        Concept first = new Concept();
        Concept second = new Concept();

        BahmniProgramEnrollmentResource.setStateTransitionReason(new PatientProgram(), first);
        BahmniProgramEnrollmentResource.setStateTransitionReason(new PatientProgram(), second);

        assertSame(second, reasonHolder().get());
    }

    @Test
    public void shouldKeepTheReasonOfOneRequestFromAnotherThread() throws Exception {
        BahmniProgramEnrollmentResource.setStateTransitionReason(new PatientProgram(), new Concept());

        AtomicReference<Object> seenByOtherThread = new AtomicReference<Object>(new Object());
        Thread otherRequest = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    seenByOtherThread.set(reasonHolder().get());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        });
        otherRequest.start();
        otherRequest.join();

        assertNull(seenByOtherThread.get());
    }

    @Test
    public void shouldNotShowTheStoredReasonThroughTheGetter() {
        BahmniProgramEnrollmentResource.setStateTransitionReason(new PatientProgram(), new Concept());

        assertNull(BahmniProgramEnrollmentResource.getStateTransitionReason(new PatientProgram()));
    }

    @SuppressWarnings("unchecked")
    private static ThreadLocal<Concept> reasonHolder() throws Exception {
        Field field = BahmniProgramEnrollmentResource.class.getDeclaredField("STATE_TRANSITION_REASON");
        field.setAccessible(true);
        return (ThreadLocal<Concept>) field.get(null);
    }
}
