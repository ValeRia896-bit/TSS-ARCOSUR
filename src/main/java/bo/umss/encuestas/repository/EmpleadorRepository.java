package bo.umss.encuestas.repository;

import bo.umss.encuestas.model.RespuestaEmpleador;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EmpleadorRepository extends JpaRepository<RespuestaEmpleador, UUID> {
}
