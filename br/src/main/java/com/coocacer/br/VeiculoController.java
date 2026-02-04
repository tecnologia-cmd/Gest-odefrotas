package com.coocacer.br;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/veiculos")
@CrossOrigin(origins = "*")
public class VeiculoController {

    @Autowired
    private VeiculoRepository repo;

    // 1. LISTAR TODOS
    @GetMapping
    public List<Veiculo> listar() {
        return repo.findAll();
    }

    // 2. CADASTRAR NOVO
    @PostMapping
    public Veiculo cadastrar(@RequestBody Veiculo veiculo) {
        // Garante que o carro nasce DISPONIVEL se não vier status
        if (veiculo.getStatus() == null) {
            veiculo.setStatus("DISPONIVEL");
        }
        return repo.save(veiculo);
    }

    // 3. EXCLUIR VEÍCULO
    @DeleteMapping("/{id}")
    public void excluir(@PathVariable Long id) {
        repo.deleteById(id);
    }

    // 4. ALTERNAR MANUTENÇÃO (O QUE FALTAVA)
    @PostMapping("/{id}/manutencao")
    public ResponseEntity<?> alternarManutencao(@PathVariable Long id) {
        Veiculo veiculo = repo.findById(id).orElse(null);

        if (veiculo == null) {
            return ResponseEntity.badRequest().body("Veículo não encontrado.");
        }

        // Se estiver EM USO, não pode ir para manutenção
        if ("OCUPADO".equals(veiculo.getStatus())) {
            return ResponseEntity.badRequest().body("Não é possível colocar em manutenção um carro que está em uso. Faça a devolução primeiro.");
        }

        // Lógica de Troca (Toggle)
        if ("MANUTENCAO".equals(veiculo.getStatus())) {
            veiculo.setStatus("DISPONIVEL"); // Sai da manutenção
        } else {
            veiculo.setStatus("MANUTENCAO"); // Entra em manutenção
        }

        return ResponseEntity.ok(repo.save(veiculo));
    }
}