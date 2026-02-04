package com.coocacer.br;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/usuarios")
@CrossOrigin(origins = "*") // Permite que o site acesse o Java
public class UsuarioController {

    @Autowired
    private UsuarioRepository usuarioRepo;

    // 1. LISTAR TODOS
    @GetMapping
    public List<Usuario> listar() {
        return usuarioRepo.findAll();
    }

    // 2. SALVAR (CRIAR)
    @PostMapping
    public Usuario salvar(@RequestBody Usuario usuario) {
        return usuarioRepo.save(usuario);
    }

    // ==================================================================
    // 3. BUSCAR POR ID (ESTE ERA O COMANDO QUE FALTAVA!)
    // ==================================================================
    @GetMapping("/{id}")
    public ResponseEntity<Usuario> buscarPorId(@PathVariable Long id) {
        return usuarioRepo.findById(id)
                .map(usuario -> ResponseEntity.ok().body(usuario))
                .orElse(ResponseEntity.notFound().build());
    }
    // ==================================================================

    // 4. ATUALIZAR (EDITAR)
    @PutMapping("/{id}")
    public ResponseEntity<Usuario> atualizar(@PathVariable Long id, @RequestBody Usuario dadosNovos) {
        return usuarioRepo.findById(id)
                .map(usuario -> {
                    usuario.setNome(dadosNovos.getNome());
                    usuario.setLogin(dadosNovos.getLogin());
                    usuario.setCargo(dadosNovos.getCargo());
                    usuario.setNumeroCnh(dadosNovos.getNumeroCnh());
                    usuario.setValidadeCnh(dadosNovos.getValidadeCnh());
                    
                    // Só muda a senha se o usuário digitou uma nova (não nula/vazia)
                    if(dadosNovos.getSenha() != null && !dadosNovos.getSenha().isEmpty()) {
                        usuario.setSenha(dadosNovos.getSenha());
                    }
                    
                    Usuario atualizado = usuarioRepo.save(usuario);
                    return ResponseEntity.ok().body(atualizado);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    // 5. DELETAR
    @DeleteMapping("/{id}")
    public ResponseEntity<?> deletar(@PathVariable Long id) {
        return usuarioRepo.findById(id)
                .map(usuario -> {
                    usuarioRepo.delete(usuario);
                    return ResponseEntity.ok().build();
                })
                .orElse(ResponseEntity.notFound().build());
    }
}