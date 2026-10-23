package com.saas.crm.repository;

import com.saas.crm.domain.entity.PedidoDetalle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PedidoDetalleRepository extends JpaRepository<PedidoDetalle, Long> {

    @Query("SELECT d FROM PedidoDetalle d " +
           "LEFT JOIN FETCH d.producto " +
           "LEFT JOIN FETCH d.variante " +
           "WHERE d.pedido.id = :pedidoId")
    List<PedidoDetalle> findByPedidoIdWithRelations(@Param("pedidoId") UUID pedidoId);
}
