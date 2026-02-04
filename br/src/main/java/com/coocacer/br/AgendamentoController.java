package com.coocacer.br;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/agendamentos")
@CrossOrigin(origins = "*")
public class AgendamentoController {

    @Autowired
    private AgendamentoRepository agendamentoRepo;

    @Autowired
    private VeiculoRepository veiculoRepo;

    @Autowired
    private UsuarioRepository usuarioRepo;

    // 1. LISTAGEM
    @GetMapping
    public List<Agendamento> listar() { return agendamentoRepo.findAll(); }

    @GetMapping("/reservas/{nome}")
    public List<Agendamento> listarReservas(@PathVariable String nome) { return agendamentoRepo.findByNomeMotoristaIgnoreCase(nome); }

    @GetMapping("/pendentes")
    public List<Agendamento> listarPendentes() { return agendamentoRepo.findByStatus("PENDENTE"); }

    // VALIDAÇÃO CNH
    private void validarCnhDoMotorista(String nomeMotorista) {
        Usuario usuario = usuarioRepo.findByNome(nomeMotorista);
        if (usuario == null) throw new RuntimeException("Usuário não encontrado.");
        if (usuario.getValidadeCnh() == null) throw new RuntimeException("Validade da CNH não cadastrada.");
        if (usuario.getValidadeCnh().isBefore(LocalDate.now())) throw new RuntimeException("CNH Vencida!");
    }

    // ====================================================================
    // 2. SAÍDA IMEDIATA (AQUI ESTÁ A CORREÇÃO DO DESTINO)
    // ====================================================================
    @PostMapping("/saida")
    public ResponseEntity<?> registrarSaida(@RequestBody DadosSaidaManual dados) {
        try {
            validarCnhDoMotorista(dados.getMotorista());

            Veiculo carro = veiculoRepo.findById(dados.getVeiculoId())
                .orElseThrow(() -> new RuntimeException("Veículo não encontrado."));

            if (!"DISPONIVEL".equals(carro.getStatus())) {
                return ResponseEntity.status(400).body("Veículo não está disponível.");
            }

            Agendamento agenda = new Agendamento();
            agenda.setVeiculo(carro);
            agenda.setNomeMotorista(dados.getMotorista());
            agenda.setDataRetirada(LocalDateTime.now());
            // Previsão de 2 horas (pode ajustar)
            agenda.setDataPreviaDevolucao(LocalDateTime.now().plusHours(2));
            agenda.setKmInicial(carro.getKmAtual());
            agenda.setStatus("PENDENTE");

            // --- AQUI PEGAMOS O QUE VOCÊ DIGITOU NA JANELINHA ---
            if (dados.getDestino() != null && !dados.getDestino().isEmpty()) {
                agenda.setMotivo(dados.getDestino());
            } else {
                agenda.setMotivo("Saída Imediata (Sem destino informado)");
            }

            return ResponseEntity.ok(agendamentoRepo.save(agenda));

        } catch (Exception e) {
            return ResponseEntity.status(400).body(e.getMessage());
        }
    }

    // OUTROS MÉTODOS
    @PostMapping("/reservar")
    public Agendamento criarReserva(@RequestBody DadosReserva dados) {
        validarCnhDoMotorista(dados.getMotorista());
        Veiculo carro = veiculoRepo.findById(dados.getVeiculoId()).orElseThrow();
        Agendamento agenda = new Agendamento();
        agenda.setVeiculo(carro);
        agenda.setNomeMotorista(dados.getMotorista());
        agenda.setDataRetirada(dados.getDataRetirada());
        agenda.setDataPreviaDevolucao(dados.getDataDevolucao());
        agenda.setMotivo(dados.getMotivo());
        agenda.setStatus("PENDENTE");
        return agendamentoRepo.save(agenda);
    }

    @PostMapping("/iniciar/{id}")
    public Agendamento iniciarViagem(@PathVariable Long id, @RequestParam(defaultValue = "COMUM") String cargo) {
        Agendamento agenda = agendamentoRepo.findById(id).orElseThrow();
        // Permite iniciar se for Admin ou se o status for RESERVADO (Aprovado)
        if (!"RESERVADO".equals(agenda.getStatus()) && !"ADMIN".equals(cargo)) {
            throw new RuntimeException("Aguarde a aprovação do Administrador.");
        }

        Veiculo carro = agenda.getVeiculo();
        if ("OCUPADO".equals(carro.getStatus())) throw new RuntimeException("Veículo já está ocupado.");

        agenda.setStatus("EM_ANDAMENTO");
        agenda.setDataRetirada(LocalDateTime.now());
        agenda.setKmInicial(carro.getKmAtual());
        carro.setStatus("OCUPADO");
        veiculoRepo.save(carro);
        return agendamentoRepo.save(agenda);
    }

    @PostMapping("/devolucao")
    public Agendamento registrarDevolucao(@RequestBody DadosDevolucao dados) {
        // Busca a viagem EM_ANDAMENTO deste veículo
        Agendamento agenda = agendamentoRepo.findFirstByVeiculoIdAndStatus(dados.getVeiculoId(), "EM_ANDAMENTO");
        
        if (agenda == null) {
            // Tenta achar uma pendente caso tenha bugado, só para garantir
            agenda = agendamentoRepo.findFirstByVeiculoIdAndStatus(dados.getVeiculoId(), "RESERVADO");
        }
        
        if (agenda == null) throw new RuntimeException("Nenhuma viagem ativa encontrada para este carro. Verifique se você clicou em 'Iniciar'.");

        int kmFinal = dados.getKmFinal() != null ? dados.getKmFinal() : agenda.getKmInicial();
        if (kmFinal < agenda.getKmInicial()) throw new RuntimeException("Erro: KM Final menor que o Inicial!");

        agenda.setKmFinal(kmFinal);
        agenda.setKmRodados(kmFinal - agenda.getKmInicial());
        agenda.setDataDevolucao(LocalDateTime.now());
        agenda.setStatus("FINALIZADO");
        agenda.setFotoUrl(dados.getFotoBase64());

        Veiculo carro = agenda.getVeiculo();
        carro.setKmAtual(kmFinal);
        carro.setStatus("DISPONIVEL");
        veiculoRepo.save(carro);
        return agendamentoRepo.save(agenda);
    }

    @PostMapping("/aprovar/{id}")
    public Agendamento aprovar(@PathVariable Long id) {
        Agendamento a = agendamentoRepo.findById(id).orElseThrow();
        a.setStatus("RESERVADO");
        return agendamentoRepo.save(a);
    }

    @DeleteMapping("/rejeitar/{id}")
    public void rejeitar(@PathVariable Long id) { agendamentoRepo.deleteById(id); }

    // ====================================================================
    // CLASSES DE DADOS (DTOs)
    // ====================================================================
    public static class DadosSaidaManual {
        private Long veiculoId;
        private String motorista;
        private String destino; // <--- O JAVA PRECISA DESSE CAMPO

        public Long getVeiculoId() { return veiculoId; }
        public void setVeiculoId(Long id) { this.veiculoId = id; }
        public String getMotorista() { return motorista; }
        public void setMotorista(String m) { this.motorista = m; }
        public String getDestino() { return destino; } 
        public void setDestino(String d) { this.destino = d; }
    }

    public static class DadosReserva {
        private Long veiculoId; private String motorista; private LocalDateTime dataRetirada; private LocalDateTime dataDevolucao; private String motivo;
        public Long getVeiculoId() { return veiculoId; } public void setVeiculoId(Long id) { this.veiculoId = id; }
        public String getMotorista() { return motorista; } public void setMotorista(String m) { this.motorista = m; }
        public LocalDateTime getDataRetirada() { return dataRetirada; } public void setDataRetirada(LocalDateTime d) { this.dataRetirada = d; }
        public LocalDateTime getDataDevolucao() { return dataDevolucao; } public void setDataDevolucao(LocalDateTime d) { this.dataDevolucao = d; }
        public String getMotivo() { return motivo; } public void setMotivo(String m) { this.motivo = m; }
    }

    public static class DadosDevolucao {
        private Long veiculoId; private Integer kmFinal; private String fotoBase64;
        public Long getVeiculoId() { return veiculoId; } public void setVeiculoId(Long id) { this.veiculoId = id; }
        public Integer getKmFinal() { return kmFinal; } public void setKmFinal(Integer k) { this.kmFinal = k; }
        public String getFotoBase64() { return fotoBase64; } public void setFotoBase64(String f) { this.fotoBase64 = f; }
    }
}