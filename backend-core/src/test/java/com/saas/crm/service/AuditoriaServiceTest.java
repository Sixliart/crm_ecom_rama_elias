package com.saas.crm.service;

import com.saas.crm.domain.entity.BitacoraAuditoria;
import com.saas.crm.domain.entity.Usuario;
import com.saas.crm.dto.auditoria.BitacoraAuditoriaResponse;
import com.saas.crm.repository.BitacoraAuditoriaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuditoriaServiceTest {

    @Mock
    private BitacoraAuditoriaRepository bitacoraAuditoriaRepository;

    @InjectMocks
    private AuditoriaService auditoriaService;

    @Test
    @DisplayName("registrarEvento persiste correctamente la entidad en el repositorio")
    void registrarEvento_persisteCorrectamente() {
        UUID tenantId = UUID.randomUUID();
        UUID usuarioId = UUID.randomUUID();
        String accion = "INICIO_SESION";
        String modulo = "AUTH";
        String detalle = "Inicio de sesión exitoso";
        String ipOrigen = "192.168.1.100";

        auditoriaService.registrarEvento(tenantId, usuarioId, accion, modulo, detalle, ipOrigen);

        ArgumentCaptor<BitacoraAuditoria> captor = ArgumentCaptor.forClass(BitacoraAuditoria.class);
        verify(bitacoraAuditoriaRepository).save(captor.capture());

        BitacoraAuditoria capturado = captor.getValue();
        assertThat(capturado.getTenantId()).isEqualTo(tenantId);
        assertThat(capturado.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(capturado.getAccion()).isEqualTo(accion);
        assertThat(capturado.getModulo()).isEqualTo(modulo);
        assertThat(capturado.getDetalle()).isEqualTo(detalle);
        assertThat(capturado.getIpOrigen()).isEqualTo(ipOrigen);
        assertThat(capturado.getFechaHora()).isNotNull();
    }

    @Test
    @DisplayName("listarPorTenant con tenantId específico consulta findByTenantIdOrderByFechaHoraDesc")
    void listarPorTenant_conTenantId() {
        UUID tenantId = UUID.randomUUID();
        UUID usuarioId = UUID.randomUUID();
        Pageable pageable = PageRequest.of(0, 10);

        Usuario mockUsuario = new Usuario();
        mockUsuario.setId(usuarioId);
        mockUsuario.setEmail("admin@empresa.com");
        mockUsuario.setNombreCompleto("Admin General");

        BitacoraAuditoria logItem = BitacoraAuditoria.builder()
                .id(1L)
                .tenantId(tenantId)
                .usuarioId(usuarioId)
                .usuario(mockUsuario)
                .accion("CREAR_PRODUCTO")
                .modulo("CATALOGO")
                .detalle("Creó producto Laptop XYZ")
                .ipOrigen("10.0.0.1")
                .fechaHora(LocalDateTime.now())
                .build();

        Page<BitacoraAuditoria> pageResult = new PageImpl<>(List.of(logItem), pageable, 1);
        when(bitacoraAuditoriaRepository.findByTenantIdOrderByFechaHoraDesc(tenantId, pageable))
                .thenReturn(pageResult);

        Page<BitacoraAuditoriaResponse> responsePage = auditoriaService.listarPorTenant(tenantId, pageable);

        assertThat(responsePage).isNotNull();
        assertThat(responsePage.getTotalElements()).isEqualTo(1);
        BitacoraAuditoriaResponse item = responsePage.getContent().get(0);
        assertThat(item.id()).isEqualTo(1L);
        assertThat(item.tenantId()).isEqualTo(tenantId);
        assertThat(item.usuarioId()).isEqualTo(usuarioId);
        assertThat(item.usuarioEmail()).isEqualTo("admin@empresa.com");
        assertThat(item.usuarioNombre()).isEqualTo("Admin General");
        assertThat(item.accion()).isEqualTo("CREAR_PRODUCTO");
        assertThat(item.modulo()).isEqualTo("CATALOGO");
    }

    @Test
    @DisplayName("listarPorTenant con tenantId nulo consulta findAllByOrderByFechaHoraDesc (SuperAdmin)")
    void listarPorTenant_conTenantIdNulo() {
        Pageable pageable = PageRequest.of(0, 10);

        BitacoraAuditoria logGlobal = BitacoraAuditoria.builder()
                .id(2L)
                .tenantId(null)
                .usuarioId(null)
                .accion("CONFIGURAR_SISTEMA")
                .modulo("SISTEMA")
                .detalle("Actualización global de parámetros")
                .ipOrigen("127.0.0.1")
                .fechaHora(LocalDateTime.now())
                .build();

        Page<BitacoraAuditoria> pageResult = new PageImpl<>(List.of(logGlobal), pageable, 1);
        when(bitacoraAuditoriaRepository.findAllByOrderByFechaHoraDesc(pageable))
                .thenReturn(pageResult);

        Page<BitacoraAuditoriaResponse> responsePage = auditoriaService.listarPorTenant(null, pageable);

        assertThat(responsePage).isNotNull();
        assertThat(responsePage.getTotalElements()).isEqualTo(1);
        assertThat(responsePage.getContent().get(0).accion()).isEqualTo("CONFIGURAR_SISTEMA");
    }
}
