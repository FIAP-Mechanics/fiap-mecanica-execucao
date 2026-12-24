package com.fiap.mecanica.execucao.infrastructure.configuration;

import com.fiap.mecanica.execucao.application.port.in.ComandoExecucaoUseCase;
import com.fiap.mecanica.execucao.application.port.in.EstoqueUseCase;
import com.fiap.mecanica.execucao.application.port.in.ExecucaoUseCase;
import com.fiap.mecanica.execucao.application.port.out.EstoqueGateway;
import com.fiap.mecanica.execucao.application.port.out.EventoGateway;
import com.fiap.mecanica.execucao.application.port.out.ExecucaoGateway;
import com.fiap.mecanica.execucao.application.port.out.MensagemProcessadaGateway;
import com.fiap.mecanica.execucao.application.port.out.ServicoGateway;
import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.fiap.mecanica.execucao.application.usecase.ComandoExecucaoInteractor;
import com.fiap.mecanica.execucao.application.usecase.EstoqueInteractor;
import com.fiap.mecanica.execucao.application.usecase.ExecucaoInteractor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class ApplicationConfiguration {

    @Bean
    public MongoTransactionManager transactionManager(MongoDatabaseFactory databaseFactory) {
        return new MongoTransactionManager(databaseFactory);
    }

    @Bean
    public EstoqueUseCase estoqueUseCase(EstoqueGateway estoqueGateway, TransacaoGateway transacaoGateway) {
        return new EstoqueInteractor(estoqueGateway, transacaoGateway);
    }

    @Bean
    public ExecucaoUseCase execucaoUseCase(ExecucaoGateway execucaoGateway, EstoqueUseCase estoqueUseCase,
                                           ServicoGateway servicoGateway, EventoGateway eventoGateway,
                                           TransacaoGateway transacaoGateway) {
        return new ExecucaoInteractor(execucaoGateway, estoqueUseCase, servicoGateway, eventoGateway, transacaoGateway);
    }

    @Bean
    public ComandoExecucaoUseCase comandoExecucaoUseCase(ExecucaoGateway execucaoGateway, EstoqueGateway estoqueGateway,
                                                         EventoGateway eventoGateway,
                                                         MensagemProcessadaGateway mensagemProcessadaGateway,
                                                         TransacaoGateway transacaoGateway) {
        return new ComandoExecucaoInteractor(execucaoGateway, estoqueGateway, eventoGateway,
                mensagemProcessadaGateway, transacaoGateway);
    }
}
