package com.saas.crm.repository;

import com.saas.crm.domain.entity.CampoProtegido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CampoProtegidoRepository extends JpaRepository<CampoProtegido, String> {

    List<CampoProtegido> findAllByOrderByRecursoAscClaveAsc();

    List<CampoProtegido> findByRecurso(String recurso);
}

