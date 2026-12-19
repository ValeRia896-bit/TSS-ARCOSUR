package bo.umss.encuestas.repository;

import bo.umss.encuestas.model.ContactoPrivado;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContactoRepository extends JpaRepository<ContactoPrivado, UUID> {
    List<ContactoPrivado> findByTipoPerfil(String tipoPerfil);
}
