package pt.uminho.megsi.parkride.contratos.pipes;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

/**
 * Esquema dos pipes «pedido», «pedido validado» e «pedido geocodificado» (Tabela 47).
 * Cada filter acrescenta campos aos que recebe.
 */
public class Pedido {
    // pipe «pedido»
    public String idPedido;
    public String idRequerente;
    public Coordenadas origem;
    public String destino;
    public Integer ocupantes;
    public Instant horaChegadaPrevista;
    public Instant dataHoraPedido;
    /** novo | edicao | recalculo (republicação pelo {O1.2.c} ou pelo {O6.5.c}). */
    public String origemPedido;
    /** FA4 do UC1.1: o Requerente decidiu prosseguir com destino fora de zona restrita. */
    public Boolean prosseguirForaZona;

    // + pipe «pedido validado» (F1)
    public String municipio;
    public Instant validadoEm;

    // + pipe «pedido geocodificado» (F2)
    public String destinoFormatado;
    public Coordenadas destinoCoordenadas;
    public Boolean zonaRestrita;
    public String idZona;
    public Instant geocodificadoEm;

    public ResumoPedido resumo() {
        ResumoPedido r = new ResumoPedido();
        r.origem = origem;
        r.destinoCoordenadas = destinoCoordenadas;
        r.ocupantes = ocupantes;
        r.horaChegadaPrevista = horaChegadaPrevista;
        return r;
    }
}
