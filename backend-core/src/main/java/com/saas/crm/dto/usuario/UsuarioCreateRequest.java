package com.saas.crm.dto.usuario;

import com.saas.crm.security.campo.CampoProtegido;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Payload de entrada para aprovisionar un nuevo usuario operacional en un Tenant.
 */
public record UsuarioCreateRequest(

        @NotBlank(message = "El nombre completo es obligatorio")
        String nombreCompleto,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email debe tener un formato válido")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 6, message = "La contraseña debe tener al menos 6 caracteres")
        String password,

        @NotNull(message = "El rol es obligatorio")
        Integer rolId,

        Integer sucursalId, // Opcional: null si el usuario tiene acceso a todas las sucursales

        @CampoProtegido("empleado.salario")
        @DecimalMin(value = "0.0", inclusive = true, message = "El salario debe ser mayor o igual a 0")
        BigDecimal salario
) {
    public UsuarioCreateRequest(
            String nombreCompleto,
            String email,
            String password,
            Integer rolId,
            Integer sucursalId
    ) {
        this(nombreCompleto, email, password, rolId, sucursalId, null);
    }
}
