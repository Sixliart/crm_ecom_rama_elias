package com.saas.crm.repository;

import com.saas.crm.domain.entity.PreOnboardingVerificacionEmail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PreOnboardingVerificacionEmailRepository extends JpaRepository<PreOnboardingVerificacionEmail, UUID> {

    Optional<PreOnboardingVerificacionEmail> findTopByEmailOrderByCreatedAtDesc(String email);

    Optional<PreOnboardingVerificacionEmail> findByEmailAndCodigo(String email, String codigo);

    Optional<PreOnboardingVerificacionEmail> findByToken(String token);

    List<PreOnboardingVerificacionEmail> findByEmail(String email);
}
