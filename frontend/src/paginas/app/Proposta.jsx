import { useState } from 'react';
import { hora } from '../../lib/formatos.js';
import { useApp } from './contexto.js';
import Opcao from './Opcao.jsx';

/** Proposta com a opção principal e as alternativas. `nova`: proposta que chegou depois de o pedido ser aceite. */
export default function Proposta({ p, proposta, nova = false }) {
  const { enviar, dispatch } = useApp();
  const [escolhida, setEscolhida] = useState(null); // evita aceitar duas vezes enquanto a resposta não chega

  const aceitar = opcao => {
    setEscolhida(opcao);
    enviar('aceitar', p.idPedido, { idProposta: proposta.idProposta, opcao });
    setTimeout(() => setEscolhida(null), 5000); // se a aceitação for recusada, os botões voltam a ficar ativos
  };
  const eliminar = () => { if (confirm('Eliminar este pedido?')) enviar('eliminar', p.idPedido); };
  const manterAnterior = () => dispatch({ tipo: 'alterar', idPedido: p.idPedido, dados: { novaProposta: null } });

  return (
    <div className="cartao proposta-principal">
      <h2>{nova ? 'Nova proposta' : 'Proposta'}</h2>
      {proposta.estimada && (
        <div className="caixa aviso"><b>Proposta estimada.</b> {proposta.motivoEstimativa}</div>
      )}
      {proposta.alternativa && (
        <div className="caixa info">
          Nenhum parque cumpria todos os critérios; esta é uma alternativa com critérios relaxados
          {proposta.criteriosRelaxados?.aviso ? ` – ${proposta.criteriosRelaxados.aviso}` : ''}.
        </div>
      )}

      <Opcao o={proposta.proposta} />
      <p className="nota">As vagas indicadas não ficam reservadas. Proposta válida até às {hora(proposta.validaAte)}.</p>

      <div className="acoes">
        <button disabled={escolhida !== null} onClick={() => aceitar(0)}>Aceitar</button>
        {nova
          ? <button className="sec" onClick={manterAnterior}>Manter a anterior</button>
          : <button className="perigo" onClick={eliminar}>Cancelar pedido</button>}
      </div>

      {proposta.alternativas?.length > 0 && (
        <>
          <h3>Alternativas</h3>
          {proposta.alternativas.map((o, i) => (
            <div className="alternativa" key={`${o.idParque}-${o.carreira}-${i}`}>
              <div>
                <b>{o.nomeParque}</b> · {o.carreira}<br />
                <small>{o.tempoTotalMin} min · chegada {hora(o.chegadaEstimada)} · {o.vagasLivres} vagas</small>
              </div>
              <button className="sec" disabled={escolhida !== null} onClick={() => aceitar(i + 1)}>Escolher</button>
            </div>
          ))}
        </>
      )}
    </div>
  );
}
