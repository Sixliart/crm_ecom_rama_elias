package com.saas.crm.repository;

import com.saas.crm.domain.entity.CarritoItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CarritoItemRepository extends JpaRepository<CarritoItem, Long> {

    Optional<CarritoItem> findByCarritoIdAndVarianteProductoId(UUID carritoId, UUID varianteProductoId);

    List<CarritoItem> findByCarritoId(UUID carritoId);

    void deleteByCarritoId(UUID carritoId);
}
