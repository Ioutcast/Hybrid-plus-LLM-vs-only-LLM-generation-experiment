package com.experiment.requestapproval;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;

@TestConfiguration
public class TestDataCleaner {

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cleanAll() {
        entityManager.createQuery("DELETE FROM AuditLog").executeUpdate();
        entityManager.createQuery("DELETE FROM Request").executeUpdate();
        entityManager.flush();
        entityManager.clear();
    }
}
