import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Em desenvolvimento (npm run dev), o Vite serve o frontend na porta 5173 e reencaminha o WebSocket
// e o painel dos simuladores para a stack Docker (nginx na porta 8000). Basta ter o docker compose a correr.
const BACKEND = process.env.BACKEND || 'http://localhost:8000';

export default defineConfig({
  plugins: [react()],
  server: {
    host: true, // aceita ligações da rede local (para abrir no telemóvel)
    proxy: {
      '/ws': { target: BACKEND.replace(/^http/, 'ws'), ws: true },
      '/sim': { target: BACKEND, changeOrigin: true },
    },
  },
});
