package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.gateway;

import com.mongodb.MongoException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class TransacaoMongoGatewayTest {

    private final TransacaoMongoGateway gateway = new TransacaoMongoGateway(mock(PlatformTransactionManager.class));
    private final AtomicInteger tentativas = new AtomicInteger();

    @Test
    void deveRepetirConflitoTransitorio() {
        String resultado = gateway.executar(() -> {
            if (tentativas.incrementAndGet() < 3) {
                throw new IllegalStateException(transitorio());
            }
            return "ok";
        });

        assertThat(resultado).isEqualTo("ok");
        assertThat(tentativas).hasValue(3);
    }

    @Test
    void deveDesistirDepoisDoLimiteDeTentativas() {
        assertThatThrownBy(() -> gateway.executar(() -> {
            tentativas.incrementAndGet();
            throw new DuplicateKeyException("repetida");
        })).isInstanceOf(DuplicateKeyException.class);

        assertThat(tentativas).hasValue(10);
    }

    @Test
    void naoDeveRepetirErroPermanente() {
        assertThatThrownBy(() -> gateway.executar(() -> {
            tentativas.incrementAndGet();
            throw new MongoException("permanente");
        })).isInstanceOf(MongoException.class);

        assertThat(tentativas).hasValue(1);
    }

    private MongoException transitorio() {
        MongoException erro = new MongoException("conflito");
        erro.addLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL);
        return erro;
    }
}
