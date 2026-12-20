package org.bahmni.module.bahmnicore;

import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.User;
import org.openmrs.api.context.Context;

/**
 * Test helper: signs in as a real, authenticated account that holds no roles and so no privileges.
 */
public final class LowPrivilegeUser {

    private static final String USERNAME = "noprivileges";
    private static final String PASSWORD = "Test1234";

    private LowPrivilegeUser() {
    }

    public static void signIn() {
        Person person = new Person();
        person.setGender("M");
        person.addName(new PersonName("No", null, "Privileges"));
        User user = new User(person);
        user.setUsername(USERNAME);
        Context.getUserService().createUser(user, PASSWORD);

        Context.logout();
        try {
            Context.authenticate(USERNAME, PASSWORD);
        } catch (org.openmrs.api.context.ContextAuthenticationException e) {
            throw new IllegalStateException("test user could not sign in", e);
        }
    }
}
