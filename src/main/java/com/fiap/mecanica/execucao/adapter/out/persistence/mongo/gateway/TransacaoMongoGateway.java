package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.gateway;

import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.mongodb.MongoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.Supplier;

@Component
public class TransacaoMongoGateway implements TransacaoGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(TransacaoMongoGateway.class);
    private static final int MAXIMO_TENTATIVAS = 10;
    private static final long ESPERA_BASE_MS = 20;

    private final TransactionTemplate transactionTemplate;

    public TransacaoMongoGateway(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public <T> T executar(Supplier<T> operacao) {
        for (int tentativa = 1; ; tentativa++) {
            try {
                return transactionTemplate.execute(status -> operacao.get());
            } catch (RuntimeException ex) {
                if (tentativa == MAXIMO_TENTATIVAS || !conflitoTransitorio(ex)) {
                    throw ex;
                }
                LOGGER.debug("Conflito de escrita na tentativa {}; repetindo a transação", tentativa);
                LockSupport.parkNanos(TimeUnit.MILLISECONDS.toNanos(
                        ThreadLocalRandom.current().nextLong(1, ESPERA_BASE_MS * tentativa + 1)));
            }
        }
    }

    private boolean conflitoTransitorio(Throwable erro) {
        for (Throwable causa = erro; causa != null; causa = causa.getCause()) {
            if (causa instanceof DuplicateKeyException || causa instanceof MongoException mongo
                    && mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL)) {
                return true;
            }
        }
        return false;
    }
}
