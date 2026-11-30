package org.bahmni.module.bahmnicore.dao.impl;

import org.bahmni.module.bahmnicore.dao.PatientStateTransitionReasonDao;
import org.bahmni.module.bahmnicore.model.PatientStateTransitionReason;
import org.hibernate.SessionFactory;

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
}
