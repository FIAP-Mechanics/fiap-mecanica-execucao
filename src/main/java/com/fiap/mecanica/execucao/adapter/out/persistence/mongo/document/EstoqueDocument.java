package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document;

import com.fiap.mecanica.execucao.domain.Estoque;
import com.fiap.mecanica.execucao.domain.Insumo;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;

@Document("estoques")
public record EstoqueDocument(
        @Id String insumoId,
        String nome,
        BigDecimal precoUnitario,
        Long quantidade,
        boolean ativo
) {
    public static EstoqueDocument deDominio(Estoque estoque) {
        Insumo insumo = estoque.getInsumo();
        return new EstoqueDocument(insumo.getId(), insumo.getNome(), insumo.getPrecoUnitario(),
                estoque.getQuantidadeInsumo(), estoque.isAtivo());
    }

    public Estoque paraDominio() {
        return Estoque.builder()
                .insumo(Insumo.builder().id(insumoId).nome(nome).precoUnitario(precoUnitario).build())
                .quantidadeInsumo(quantidade)
                .ativo(ativo)
                .build();
    }
}
