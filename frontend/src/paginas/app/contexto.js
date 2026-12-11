import { createContext, useContext } from 'react';

/**
 * O que os componentes da App partilham:
 *  estado, dispatch     pedidos guardados no dispositivo (ver estadoPedidos.js)
 *  enviar(acao, id, d)  envia um comando ao Gateway
 *  submeter(dados, prosseguirForaZona)  cria um pedido
 *  zonas                zonas de acesso restrito, para os mapas
 */
export const AppContexto = createContext(null);
export const useApp = () => useContext(AppContexto);
