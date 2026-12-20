package org.bahmni.module.bahmnicore.service.impl;

import org.bahmni.module.bahmnicore.BaseIntegrationTest;
import org.bahmni.module.bahmnicore.LowPrivilegeUser;
import org.bahmni.module.bahmnicore.contract.NoteRequestResponse;
import org.bahmni.module.bahmnicore.model.Note;
import org.bahmni.module.bahmnicore.service.NoteService;
import org.junit.Test;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.context.Context;

import java.util.Collections;

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * bahmni-core-014b: any logged-in account could create or modify clinical notes.
 */
public class NoteServiceAuthorizationIT extends BaseIntegrationTest {

    @Test
    public void shouldRefuseNoteCreationForAccountWithoutEditNotes() {
        LowPrivilegeUser.signIn();

        try {
            Context.getService(NoteService.class).createNotes(Collections.singletonList(new Note()));
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }
    }

    @Test
    public void shouldRefuseSingleNoteCreationForAccountWithoutEditNotes() {
        LowPrivilegeUser.signIn();

        try {
            Context.getService(NoteService.class).createNote(new Note());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }
    }

    @Test
    public void shouldRefuseNoteUpdateForAccountWithoutEditNotes() {
        LowPrivilegeUser.signIn();

        try {
            Context.getService(NoteService.class).updateNote(1, new NoteRequestResponse());
            fail("expected APIAuthenticationException");
        } catch (APIAuthenticationException expected) {
            // refused as intended
        }
    }

    @Test
    public void shouldStillAcceptNotesForAdministrator() throws Exception {
        assertTrue(Context.getService(NoteService.class).createNotes(Collections.<Note>emptyList()).isEmpty());
    }
}
