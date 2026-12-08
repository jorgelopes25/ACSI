package pt.uminho.megsi.parkride.simuladores;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Painel de demonstração: liga e desliga as falhas dos sistemas externos. */
@RestController
@RequestMapping("/admin")
public class AdminController {
    private final Falhas falhas;
    private final BilheticaSimulador bilhetica;

    public AdminController(Falhas falhas, BilheticaSimulador bilhetica) {
        this.falhas = falhas;
        this.bilhetica = bilhetica;
    }

    @GetMapping("/estado")
    public Map<String, Object> estado() {
        return Map.of("falhas", falhas.todas(), "descricoes", Falhas.DESCRICOES,
                "cobrancasPorChave", bilhetica.cobrancasPorChave());
    }

    @PostMapping("/falhas/{chave}")
    public Map<String, Object> definir(@PathVariable String chave, @RequestParam boolean ativa) {
        falhas.definir(chave, ativa);
        return estado();
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public Map<String, String> indisponivel(IllegalStateException e) {
        return Map.of("erro", e.getMessage());
    }
}
