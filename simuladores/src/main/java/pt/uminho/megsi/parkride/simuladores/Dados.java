package pt.uminho.megsi.parkride.simuladores;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.util.List;

/** Dados de exemplo: locais reais, parques, carreiras e paragens inventados. */
public final class Dados {
    private Dados() {}

    public record ParqueSim(String id, String nome, String municipio, Coordenadas posicao, int capacidade,
                            String paragem, boolean proximo) {}

    public record ParagemSim(String id, String nome, Coordenadas posicao) {}

    public record CarreiraSim(String id, String nome, String operador, List<String> paragens, List<Integer> offsets,
                              int periodoMin, int desfasamentoMin) {}

    public record Local(String morada, List<String> aliases, Coordenadas posicao) {}

    public static final List<ParqueSim> PARQUES = List.of(
            new ParqueSim("PK-PNT", "Parque Ponte", "Guimarães", new Coordenadas(41.4705, -8.3275), 250, "PG-PNT-01", true),
            new ParqueSim("PK-SLV", "Parque Silvares", "Guimarães", new Coordenadas(41.4570, -8.3125), 120, "PG-SLV-02", true),
            new ParqueSim("PK-PEV", "Parque Pevidém", "Guimarães", new Coordenadas(41.4170, -8.3290), 300, "PG-PEV-01", true),
            new ParqueSim("PK-AZU", "Parque Azurém", "Guimarães", new Coordenadas(41.4525, -8.2860), 180, "PG-AZU-01", true),
            new ParqueSim("PK-TAI", "Parque Caldas das Taipas", "Guimarães", new Coordenadas(41.4870, -8.3470), 200, "PG-TAI-01", false),
            new ParqueSim("PK-BRG-EST", "Parque Estádio Municipal", "Braga", new Coordenadas(41.5627, -8.4300), 400, "PG-BRG-EST", true));

    public static final List<ParagemSim> PARAGENS = List.of(
            new ParagemSim("PG-TAI-01", "Caldas das Taipas (Parque)", new Coordenadas(41.4867, -8.3466)),
            new ParagemSim("PG-PNT-01", "Ponte (Parque)", new Coordenadas(41.4708, -8.3270)),
            new ParagemSim("PG-SLV-02", "Silvares (Parque)", new Coordenadas(41.4573, -8.3120)),
            new ParagemSim("PG-PEV-01", "Pevidém (Parque)", new Coordenadas(41.4173, -8.3285)),
            new ParagemSim("PG-AZU-01", "Azurém (Parque)", new Coordenadas(41.4522, -8.2865)),
            new ParagemSim("PG-MUR-01", "Mumadona", new Coordenadas(41.4470, -8.2925)),
            new ParagemSim("PG-TOU-01", "Toural", new Coordenadas(41.4420, -8.2963)),
            new ParagemSim("PG-BRG-EST", "Estádio Municipal (Parque)", new Coordenadas(41.5624, -8.4295)),
            new ParagemSim("PG-BRG-AV", "Avenida Central", new Coordenadas(41.5503, -8.4225)));

    public static final List<CarreiraSim> CARREIRAS = List.of(
            new CarreiraSim("CR-G51", "Taipas – Ponte – Silvares – Toural", "Guimabus",
                    List.of("PG-TAI-01", "PG-PNT-01", "PG-SLV-02", "PG-TOU-01"), List.of(0, 7, 13, 25), 15, 2),
            new CarreiraSim("CR-G21", "Silvares – Toural", "Guimabus",
                    List.of("PG-SLV-02", "PG-TOU-01"), List.of(0, 12), 20, 5),
            new CarreiraSim("CR-G33", "Pevidém – Toural", "Guimabus",
                    List.of("PG-PEV-01", "PG-TOU-01"), List.of(0, 16), 30, 10),
            new CarreiraSim("CR-G10", "Azurém – Mumadona – Toural", "Guimabus",
                    List.of("PG-AZU-01", "PG-MUR-01", "PG-TOU-01"), List.of(0, 5, 9), 10, 0),
            new CarreiraSim("CR-B02", "Estádio – Avenida Central", "TUB",
                    List.of("PG-BRG-EST", "PG-BRG-AV"), List.of(0, 12), 12, 4));

    public static final List<Local> LOCAIS = List.of(
            new Local("Largo da Oliveira, 4800-438 Guimarães", List.of("oliveira", "nossa senhora da oliveira"), new Coordenadas(41.4433, -8.2950)),
            new Local("Largo do Toural, 4800-153 Guimarães", List.of("toural"), new Coordenadas(41.4423, -8.2958)),
            new Local("Paço dos Duques de Bragança, 4810-245 Guimarães", List.of("paco dos duques", "duques"), new Coordenadas(41.4466, -8.2903)),
            new Local("Castelo de Guimarães, 4810-245 Guimarães", List.of("castelo"), new Coordenadas(41.4479, -8.2903)),
            new Local("Rua de Santa Maria, 4810-443 Guimarães", List.of("santa maria"), new Coordenadas(41.4449, -8.2938)),
            new Local("Rua de Santo António, 4800-162 Guimarães", List.of("santo antonio"), new Coordenadas(41.4428, -8.2972)),
            new Local("Universidade do Minho – Campus de Azurém, 4800-058 Guimarães", List.of("azurem", "universidade do minho", "uminho"), new Coordenadas(41.4527, -8.2896)),
            new Local("Estação de Guimarães, 4800-019 Guimarães", List.of("estacao", "comboio"), new Coordenadas(41.4392, -8.2919)),
            new Local("Caldas das Taipas, 4805 Guimarães", List.of("taipas", "caldas das taipas"), new Coordenadas(41.4836, -8.3496)),
            new Local("Sé de Braga, 4700-424 Braga", List.of("se de braga", "se"), new Coordenadas(41.5499, -8.4272)),
            new Local("Avenida Central, 4710-229 Braga", List.of("avenida central"), new Coordenadas(41.5508, -8.4226)),
            new Local("Rua de Santo António, 4700-000 Braga", List.of("santo antonio"), new Coordenadas(41.5495, -8.4240)));

    public static ParqueSim parque(String id) {
        return PARQUES.stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }

    public static ParagemSim paragem(String id) {
        return PARAGENS.stream().filter(p -> p.id().equals(id)).findFirst().orElseThrow();
    }
}
