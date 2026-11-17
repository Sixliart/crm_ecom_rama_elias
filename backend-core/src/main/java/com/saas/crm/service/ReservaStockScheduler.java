package com.saas.crm.service;

import com.saas.crm.domain.entity.Pedido;
import com.saas.crm.domain.entity.PedidoDetalle;

import com.saas.crm.repository.PagoRepository;
import com.saas.crm.repository.PedidoRepository;
import com.saas.crm.repository.StockSucursalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Tarea programada que ejecuta cada 2 minutos para detectar pedidos con reserva
 * de stock expirada (> 15 minutos en estado PENDIENTE_PAGO) y liberar
 * atómicamente
 * el inventario reservado en StockSucursal.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReservaStockScheduler {

    private final PedidoRepository pedidoRepository;
    private final StockSucursalRepository stockSucursalRepository;
    private final PagoRepository pagoRepository;

    @Scheduled(fixedDelay = 120000) // Cada 2 minutos
    @Transactional
    public void liberarReservasExpiradas() {
        LocalDateTime ahora = LocalDateTime.now();
        List<Pedido> pedidosExpirados = pedidoRepository.findPedidosExpirados(ahora);

        if (pedidosExpirados.isEmpty()) {
            return;
        }

        log.info("Iniciando liberación de stock para {} pedidos vencidos con reserva expirada.",
                pedidosExpirados.size());

        for (Pedido pedido : pedidosExpirados) {
            try {
                Integer sucursalId = pedido.getSucursal() != null ? pedido.getSucursal().getId() : null;

                if (sucursalId != null) {
                    for (PedidoDetalle detalle : pedido.getDetalles()) {
                        if (detalle.getVariante() != null) {
                            stockSucursalRepository
                                    .findBySucursalAndVarianteForUpdate(sucursalId, detalle.getVariante().getId(), pedido.getTenant().getId())
                                    .ifPresent(stock -> {
                                        stock.liberar(detalle.getCantidad());
                                        stockSucursalRepository.save(stock);
                                        log.debug("Liberadas {} unidades de variante {} en sucursal {}",
                                                detalle.getCantidad(), detalle.getVariante().getNombreVariante(),
                                                sucursalId);
                                    });
                        }
                    }
                }

                pedido.setEstado("CANCELADO_EXPIRADO");
                pedidoRepository.save(pedido);

                pagoRepository.findFirstByPedidoIdOrderByCreatedAtDesc(pedido.getId()).ifPresent(pago -> {
                    if ("PENDIENTE".equalsIgnoreCase(pago.getEstado())) {
                        pago.setEstado("RECHAZADO");
                        pagoRepository.save(pago);
                    }
                });

                log.info("Pedido {} expirado. Stock reservado liberado y estado actualizado a CANCELADO_EXPIRADO.",
                        pedido.getNumeroPedido());

            } catch (Exception ex) {
                log.error("Error al liberar stock del pedido expirado {}: {}", pedido.getId(), ex.getMessage(), ex);
            }
        }
    }
}
