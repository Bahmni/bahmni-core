package org.openmrs.module.bahmnicore.web.v1_0.resource;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.lang.reflect.Field;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

// Same setup as BahmniProgramEnrollmentResourceIdentifiersTest. update(), which reads the program and the reason
// concept through Context, is not tested here: mocking Context breaks other tests in this module, because its static
// initialisation starts log4j, which fails outside a running server.
@RunWith(PowerMockRunner.class)
@SuppressStaticInitializationFor("org.openmrs.module.webservices.rest.web.RestConstants")
public class BahmniProgramEnrollmentResourceStateTransitionReasonTest {

    @Test
    public void shouldHoldNoThreadLocalBecauseTheResourceIsSharedByAllRequests() {
        for (Field field : BahmniProgramEnrollmentResource.class.getDeclaredFields()) {
            assertFalse("the resource must not hold request state: " + field.getName(),
                    ThreadLocal.class.isAssignableFrom(field.getType()));
        }
    }

    @Test
    public void shouldShowTheReasonOnTheStateItWasGivenFor() {
        Map<String, Object> reopened = renderedState("reopened-state-uuid");
        Map<String, Object> reason = new HashMap<String, Object>();
        reason.put("uuid", "reason-uuid");
        reason.put("display", "Data entry error");

        BahmniProgramEnrollmentResource.addReasonsToStates(Arrays.asList(reopened),
                Collections.<String, Object>singletonMap("reopened-state-uuid", reason));

        assertSame(reason, reopened.get("reason"));
    }

    @Test
    public void shouldLeaveAStateWithoutAReasonAsItIs() {
        Map<String, Object> finalized = renderedState("finalized-state-uuid");

        BahmniProgramEnrollmentResource.addReasonsToStates(Arrays.asList(finalized),
                Collections.<String, Object>singletonMap("reopened-state-uuid", new HashMap<String, Object>()));

        assertFalse(finalized.containsKey("reason"));
    }

    @Test
    public void shouldGiveEachStateItsOwnReason() {
        Map<String, Object> first = renderedState("first-state-uuid");
        Map<String, Object> second = renderedState("second-state-uuid");
        Map<String, Object> firstReason = Collections.<String, Object>singletonMap("display", "Data entry error");
        Map<String, Object> secondReason = Collections.<String, Object>singletonMap("display", "Cancelled in error");
        Map<String, Object> reasons = new HashMap<String, Object>();
        reasons.put("first-state-uuid", firstReason);
        reasons.put("second-state-uuid", secondReason);

        BahmniProgramEnrollmentResource.addReasonsToStates(Arrays.asList(first, second), reasons);

        assertSame(firstReason, first.get("reason"));
        assertSame(secondReason, second.get("reason"));
    }

    @Test
    public void shouldSkipAnythingThatIsNotARenderedState() {
        BahmniProgramEnrollmentResource.addReasonsToStates(Arrays.<Object>asList("not a map", null), new HashMap<String, Object>());
    }

    private static Map<String, Object> renderedState(String uuid) {
        Map<String, Object> state = new HashMap<String, Object>();
        state.put("uuid", uuid);
        return state;
    }
}
