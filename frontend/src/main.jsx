import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AvisosProvider } from './componentes/Avisos.jsx';
import PaginaApp from './paginas/app/PaginaApp.jsx';
import PaginaPortal from './paginas/portal/PaginaPortal.jsx';
import PaginaDemo from './paginas/demo/PaginaDemo.jsx';
import './estilos/base.css';

// Três páginas na mesma aplicação:
//   /          App do visitante (Requerente de Viagem / Viajante)
//   /portal    Portal Municipal
//   /demo      painel de demonstração
// Os endereços antigos (/portal.html, /demo.html) continuam a funcionar.
createRoot(document.getElementById('raiz')).render(
  <StrictMode>
    <BrowserRouter>
      <AvisosProvider>
        <Routes>
          <Route path="/portal/*" element={<PaginaPortal />} />
          <Route path="/portal.html" element={<Navigate to="/portal" replace />} />
          <Route path="/demo" element={<PaginaDemo />} />
          <Route path="/demo.html" element={<Navigate to="/demo" replace />} />
          <Route path="/index.html" element={<Navigate to="/" replace />} />
          <Route path="/*" element={<PaginaApp />} />
        </Routes>
      </AvisosProvider>
    </BrowserRouter>
  </StrictMode>,
);

// Service worker (só na versão compilada): a App abre sem rede e mostra os títulos guardados.
if (import.meta.env.PROD && 'serviceWorker' in navigator) {
  navigator.serviceWorker.register('/sw.js').catch(() => {});
}
