package bo.umss.encuestas.repository;

import bo.umss.encuestas.model.RespuestaTitulado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TituladoRepository extends JpaRepository<RespuestaTitulado, UUID> {
}
