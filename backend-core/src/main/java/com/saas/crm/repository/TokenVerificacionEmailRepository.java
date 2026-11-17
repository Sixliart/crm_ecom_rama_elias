package com.saas.crm.repository;

import com.saas.crm.domain.entity.Cliente;
import com.saas.crm.domain.entity.TokenVerificacionEmail;
import com.saas.crm.domain.entity.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TokenVerificacionEmailRepository extends JpaRepository<TokenVerificacionEmail, UUID> {

    Optional<TokenVerificacionEmail> findByToken(String token);

    List<TokenVerificacionEmail> findByUsuarioAndUsadoFalse(Usuario usuario);

    List<TokenVerificacionEmail> findByClienteAndUsadoFalse(Cliente cliente);
}

