package org.bahmni.module.bahmnicore.dao.impl;

import org.bahmni.module.bahmnicore.dao.PatientStateTransitionReasonDao;
import org.bahmni.module.bahmnicore.model.PatientStateTransitionReason;
import org.hibernate.SessionFactory;
import org.hibernate.criterion.Restrictions;
import org.openmrs.PatientProgram;

import java.util.List;

public class PatientStateTransitionReasonDaoImpl implements PatientStateTransitionReasonDao {

    private SessionFactory sessionFactory;

    public void setSessionFactory(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    @Override
    public PatientStateTransitionReason save(PatientStateTransitionReason patientStateTransitionReason) {
        sessionFactory.getCurrentSession().saveOrUpdate(patientStateTransitionReason);
        return patientStateTransitionReason;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<PatientStateTransitionReason> getByPatientProgram(PatientProgram patientProgram) {
        return sessionFactory.getCurrentSession()
                .createCriteria(PatientStateTransitionReason.class, "reason")
                .createAlias("reason.patientState", "state")
                .add(Restrictions.eq("state.patientProgram", patientProgram))
                .add(Restrictions.eq("reason.voided", false))
                .list();
    }
}
