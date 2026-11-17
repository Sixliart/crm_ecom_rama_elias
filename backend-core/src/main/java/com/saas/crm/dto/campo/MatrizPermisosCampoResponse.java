package com.saas.crm.dto.campo;

import com.saas.crm.dto.rol.RolResponse;

import java.util.List;

public record MatrizPermisosCampoResponse(
        List<CampoProtegidoResponse> campos,
        List<RolResponse> roles,
        List<PermisoCampoItemDTO> permisos
) {}

