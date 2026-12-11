import { NavLink } from 'react-router-dom';

/**
 * Barra de navegação.
 * - Telemóvel: fixa no fundo do ecrã, com ícone e rótulo por cima um do outro.
 * - variante="lateral": a partir de 960 px passa a barra lateral à esquerda (Portal).
 * - variante="inferior": a partir de 960 px desaparece (a App já mostra a lista à esquerda).
 *
 * itens: [{ para, rotulo, Icone, contador?, fim? (só ativo no endereço exato), ativo? (força o estado) }]
 * extra: elementos acrescentados no fim (p. ex. o botão Sair).
 */
export default function Navegacao({ itens, variante = 'inferior', titulo, extra, rotulo = 'Navegação principal' }) {
  return (
    <nav className={`navegacao ${variante}`} aria-label={rotulo}>
      {titulo && <p className="nav-titulo">{titulo}</p>}
      {itens.map(({ para, rotulo: r, Icone, contador, fim, ativo, soLargo }) => (
        <NavLink key={para} to={para} end={fim}
                 className={({ isActive }) => `nav-item ${(ativo ?? isActive) ? 'ativo' : ''} ${soLargo ? 'so-largo' : ''}`}>
          <Icone />
          <span>{r}</span>
          {contador > 0 && <b className="contador">{contador}</b>}
        </NavLink>
      ))}
      {extra}
    </nav>
  );
}
