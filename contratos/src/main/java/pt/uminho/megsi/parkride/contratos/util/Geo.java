package pt.uminho.megsi.parkride.contratos.util;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.util.List;

public final class Geo {
    private Geo() {}

    /** Caixa envolvente aproximada dos 5 municípios do Pentágono Urbano. */
    public static boolean dentroDoPentagono(Coordenadas c) {
        return c.lat() >= 41.30 && c.lat() <= 41.85 && c.lon() >= -8.95 && c.lon() <= -8.15;
    }

    public static double distanciaM(Coordenadas a, Coordenadas b) {
        double r = 6_371_000;
        double dLat = Math.toRadians(b.lat() - a.lat());
        double dLon = Math.toRadians(b.lon() - a.lon());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(a.lat())) * Math.cos(Math.toRadians(b.lat()))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * r * Math.asin(Math.sqrt(h));
    }

    public static double distanciaKm(Coordenadas a, Coordenadas b) {
        return distanciaM(a, b) / 1000.0;
    }

    /** Estimativa pela distância (alternativa da DA4): fator de sinuosidade 1,3. */
    public static int minutosEstimados(Coordenadas a, Coordenadas b, double kmh) {
        double km = distanciaKm(a, b) * 1.3;
        return (int) Math.max(1, Math.round(km / kmh * 60));
    }

    /** Ray casting; limites como lista de [lat, lon]. */
    public static boolean dentroDoPoligono(Coordenadas p, List<List<Double>> limites) {
        if (limites == null || limites.size() < 3) return false;
        boolean dentro = false;
        for (int i = 0, j = limites.size() - 1; i < limites.size(); j = i++) {
            double yi = limites.get(i).get(0), xi = limites.get(i).get(1);
            double yj = limites.get(j).get(0), xj = limites.get(j).get(1);
            boolean cruza = (yi > p.lat()) != (yj > p.lat())
                    && p.lon() < (xj - xi) * (p.lat() - yi) / (yj - yi) + xi;
            if (cruza) dentro = !dentro;
        }
        return dentro;
    }

    public static String normalizar(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase().trim();
    }
}
