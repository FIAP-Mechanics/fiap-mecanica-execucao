package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.gateway;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.EstoqueDocument;
import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository.EstoqueMongoRepository;
import com.fiap.mecanica.execucao.application.port.out.EstoqueGateway;
import com.fiap.mecanica.execucao.domain.Estoque;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@AllArgsConstructor
@Component
public class EstoqueMongoGateway implements EstoqueGateway {

    private final EstoqueMongoRepository repository;

    @Override
    public List<Estoque> buscarTodosAtivos() {
        return repository.findAllByAtivoTrue().stream().map(EstoqueDocument::paraDominio).toList();
    }

    @Override
    public Optional<Estoque> buscarPorIdInsumo(String idInsumo) {
        return repository.findById(idInsumo).map(EstoqueDocument::paraDominio);
    }

    @Override
    public Estoque salvar(Estoque estoque) {
        return repository.save(EstoqueDocument.deDominio(estoque)).paraDominio();
    }
}
