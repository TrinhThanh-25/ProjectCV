package com.example.demo.fixture.common;

import jakarta.persistence.EntityManager;
import java.util.function.Supplier;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Database fixture contract: creation methods persist, flush and clear their setup.
 * They join RepositoryIT transactions or commit setup before ServiceIT calls.
 * Keep these fixtures separate from the in-memory factories under testdata/.
 */
public abstract class JpaFixtureSupport {

    protected final EntityManager entityManager;
    protected final PlatformTransactionManager transactionManager;
    private final TransactionTemplate transactions;

    protected JpaFixtureSupport(
        EntityManager entityManager,
        PlatformTransactionManager transactionManager
    ) {
        this.entityManager = entityManager;
        this.transactionManager = transactionManager;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    /** Join a RepositoryIT transaction, or commit fixture setup before a ServiceIT act. */
    protected <T> T persistFixture(Supplier<T> setup) {
        return transactions.execute(status -> {
            T result = setup.get();
            entityManager.flush();
            entityManager.clear();
            return result;
        });
    }
}
