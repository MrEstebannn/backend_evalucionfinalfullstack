package cl.hype.tienda;

import org.springframework.context.annotation.Profile;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.security.Principal;
import java.util.List;

@RestController
@Profile({"identidad", "integrado"})
@RequestMapping("/api/v1/usuarios")
class UsuariosController {
    private final Usuarios usuarios;
    private final UsuariosService servicio;
    UsuariosController(Usuarios usuarios, UsuariosService servicio) {
        this.usuarios = usuarios;
        this.servicio = servicio; }

    @GetMapping List<Usuario> listar() { return usuarios.findAll(); }

    @GetMapping("/{run}") Usuario obtener(@PathVariable String run) {
        return usuarios.findById(run).orElseThrow(CatalogoService::falta);
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Usuario crear(@Valid @RequestBody UsuariosService.Datos datos) { return servicio.crear(datos, datos.tipo()); }

    @PutMapping("/{run}") Usuario editar(@PathVariable String run, @Valid @RequestBody UsuariosService.Datos datos, Principal actor) {
        Usuario u = obtener(run);
        if (!run.equals(datos.run()) || (run.equals(actor.getName()) && !u.tipo.equals(datos.tipo())))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Conserva el RUN y tu propio rol");
        return servicio.guardar(u, datos, datos.tipo());
    }

    @DeleteMapping("/{run}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void borrar(@PathVariable String run, Principal actor) {
        if (run.equals(actor.getName())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Tu cuenta está en uso");
        usuarios.delete(obtener(run));
    }
}
