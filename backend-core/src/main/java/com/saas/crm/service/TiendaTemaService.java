package com.saas.crm.service;

import com.saas.crm.domain.entity.Tenant;
import com.saas.crm.domain.entity.TiendaTema;
import com.saas.crm.dto.tema.ImagenUploadResponse;
import com.saas.crm.dto.tema.TiendaTemaResponse;
import com.saas.crm.dto.tema.TiendaTemaUpdateRequest;
import com.saas.crm.exception.BadRequestException;
import com.saas.crm.exception.ResourceNotFoundException;
import com.saas.crm.repository.TenantRepository;
import com.saas.crm.repository.TiendaTemaRepository;
import com.saas.crm.security.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class TiendaTemaService {

    private final TiendaTemaRepository tiendaTemaRepository;
    private final TenantRepository tenantRepository;

    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3}|[A-Fa-f0-9]{8})$");
    private static final long MAX_FILE_SIZE = 2 * 1024 * 1024; // 2 MB

    private static final Set<String> FUENTES_PERMITIDAS = Set.of(
            "Inter",
            "Roboto",
            "Open Sans",
            "Poppins",
            "Montserrat",
            "Lato",
            "Playfair Display",
            "Merriweather",
            "Lora",
            "Cinzel",
            "Oswald",
            "Bebas Neue",
            "Impact",
            "Anton",
            "Raleway",
            "Outfit",
            "Plus Jakarta Sans"
    );

    private static final String UPLOAD_DIR = "uploads";

    /**
     * Obtiene el tema visual para el tenant del contexto actual (Admin).
     */
    @Transactional(readOnly = true)
    public TiendaTemaResponse obtenerTemaAdmin() {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("No se encontró tenant activo en el contexto de seguridad.");
        }
        return mapToResponse(obtenerOCrearTemaPorDefecto(tenantId));
    }

    /**
     * Actualiza el tema visual para el tenant del contexto actual (Admin).
     */
    @Transactional
    public TiendaTemaResponse actualizarTemaAdmin(TiendaTemaUpdateRequest request) {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("No se encontró tenant activo en el contexto de seguridad.");
        }

        validarUpdateRequest(request);

        TiendaTema tema = obtenerOCrearTemaPorDefecto(tenantId);
        tema.setColorPrimario(request.getColorPrimario().trim());
        tema.setColorSecundario(request.getColorSecundario().trim());
        tema.setColorAcento(request.getColorAcento().trim());
        tema.setColorFondo(request.getColorFondo().trim());
        tema.setColorTexto(request.getColorTexto().trim());
        tema.setHeroColorInicio(request.getHeroColorInicio().trim());
        tema.setHeroColorFin(request.getHeroColorFin().trim());
        tema.setHeroImagenUrl(request.getHeroImagenUrl() != null && !request.getHeroImagenUrl().isBlank() ? request.getHeroImagenUrl().trim() : null);
        tema.setFuenteTitulos(request.getFuenteTitulos().trim());
        tema.setFuenteTexto(request.getFuenteTexto().trim());
        tema.setLogoUrl(request.getLogoUrl() != null && !request.getLogoUrl().isBlank() ? request.getLogoUrl().trim() : null);

        TiendaTema guardado = tiendaTemaRepository.save(tema);
        log.info("Tema de tienda actualizado con éxito para tenantId: {}", tenantId);
        return mapToResponse(guardado);
    }

    /**
     * Obtiene el tema visual público por slug de la tienda.
     */
    @Transactional(readOnly = true)
    public TiendaTemaResponse obtenerTemaPorSlug(String slug) {
        if (slug == null || slug.isBlank()) {
            throw new BadRequestException("El slug de la tienda es requerido.");
        }
        Tenant tenant = tenantRepository.findBySubdominioIgnoreCase(slug.trim())
                .orElseThrow(() -> new ResourceNotFoundException("No se encontró tienda con el slug especificado: " + slug));

        return mapToResponse(obtenerOCrearTemaPorDefecto(tenant.getId()));
    }

    /**
     * Subida de logo de la tienda para el tenant del contexto.
     */
    @Transactional
    public ImagenUploadResponse subirLogo(MultipartFile archivo) {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("No se encontró tenant activo en el contexto de seguridad.");
        }

        String url = procesarYGuardarArchivo(archivo, tenantId, "logo");
        TiendaTema tema = obtenerOCrearTemaPorDefecto(tenantId);
        tema.setLogoUrl(url);
        tiendaTemaRepository.save(tema);

        return ImagenUploadResponse.builder()
                .url(url)
                .fileName(archivo.getOriginalFilename())
                .size(archivo.getSize())
                .contentType(archivo.getContentType())
                .build();
    }

    /**
     * Subida de banner del hero para el tenant del contexto.
     */
    @Transactional
    public ImagenUploadResponse subirBanner(MultipartFile archivo) {
        UUID tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            throw new BadRequestException("No se encontró tenant activo en el contexto de seguridad.");
        }

        String url = procesarYGuardarArchivo(archivo, tenantId, "banner");
        TiendaTema tema = obtenerOCrearTemaPorDefecto(tenantId);
        tema.setHeroImagenUrl(url);
        tiendaTemaRepository.save(tema);

        return ImagenUploadResponse.builder()
                .url(url)
                .fileName(archivo.getOriginalFilename())
                .size(archivo.getSize())
                .contentType(archivo.getContentType())
                .build();
    }

    private TiendaTema obtenerOCrearTemaPorDefecto(UUID tenantId) {
        return tiendaTemaRepository.findByTenantId(tenantId)
                .orElseGet(() -> {
                    Tenant tenant = tenantRepository.findById(tenantId)
                            .orElseThrow(() -> new ResourceNotFoundException("Tenant no encontrado: " + tenantId));
                    String primario = tenant.getColorPrimario() != null && !tenant.getColorPrimario().isBlank()
                            ? tenant.getColorPrimario() : "#2563eb";
                    String secundario = tenant.getColorSecundario() != null && !tenant.getColorSecundario().isBlank()
                            ? tenant.getColorSecundario() : "#0f172a";
                    String logo = tenant.getLogoUrl() != null && !tenant.getLogoUrl().isBlank()
                            ? tenant.getLogoUrl() : null;

                    TiendaTema nuevo = TiendaTema.builder()
                            .tenant(tenant)
                            .colorPrimario(primario)
                            .colorSecundario(secundario)
                            .colorAcento("#38bdf8")
                            .colorFondo("#f8fafc")
                            .colorTexto("#0f172a")
                            .heroColorInicio(primario)
                            .heroColorFin(secundario)
                            .logoUrl(logo)
                            .fuenteTitulos("Inter")
                            .fuenteTexto("Inter")
                            .build();
                    return tiendaTemaRepository.save(nuevo);
                });
    }

    private void validarUpdateRequest(TiendaTemaUpdateRequest request) {
        validarHex(request.getColorPrimario(), "colorPrimario");
        validarHex(request.getColorSecundario(), "colorSecundario");
        validarHex(request.getColorAcento(), "colorAcento");
        validarHex(request.getColorFondo(), "colorFondo");
        validarHex(request.getColorTexto(), "colorTexto");
        validarHex(request.getHeroColorInicio(), "heroColorInicio");
        validarHex(request.getHeroColorFin(), "heroColorFin");

        if (!FUENTES_PERMITIDAS.contains(request.getFuenteTitulos().trim())) {
            throw new BadRequestException("La fuente de títulos '" + request.getFuenteTitulos() + "' no está permitida. Opciones: " + FUENTES_PERMITIDAS);
        }
        if (!FUENTES_PERMITIDAS.contains(request.getFuenteTexto().trim())) {
            throw new BadRequestException("La fuente de texto '" + request.getFuenteTexto() + "' no está permitida. Opciones: " + FUENTES_PERMITIDAS);
        }
    }

    private void validarHex(String color, String campo) {
        if (color == null || !HEX_COLOR_PATTERN.matcher(color.trim()).matches()) {
            throw new BadRequestException("El campo '" + campo + "' debe ser un color hexadecimal válido (ej. #2563eb). Valor recibido: " + color);
        }
    }

    private String procesarYGuardarArchivo(MultipartFile archivo, UUID tenantId, String prefix) {
        if (archivo == null || archivo.isEmpty()) {
            throw new BadRequestException("El archivo es obligatorio.");
        }

        if (archivo.getSize() > MAX_FILE_SIZE) {
            throw new BadRequestException("El archivo excede el tamaño máximo permitido de 2 MB.");
        }

        String extension = validarTipoRealImagen(archivo);

        String uniqueFileName = prefix + "_" + UUID.randomUUID() + "." + extension;
        Path tenantUploadDir = Paths.get(UPLOAD_DIR, tenantId.toString());

        try {
            if (!Files.exists(tenantUploadDir)) {
                Files.createDirectories(tenantUploadDir);
            }

            Path destino = tenantUploadDir.resolve(uniqueFileName);
            Files.copy(archivo.getInputStream(), destino, StandardCopyOption.REPLACE_EXISTING);

            // URL pública relativa
            return "/uploads/" + tenantId + "/" + uniqueFileName;
        } catch (IOException e) {
            log.error("Error al guardar archivo en disco: {}", e.getMessage(), e);
            throw new RuntimeException("Error al almacenar el archivo en disco", e);
        }
    }

    /**
     * Valida el tipo real del archivo por contenido (magic bytes / signatures).
     * Soporta PNG, JPEG, WEBP. Retorna la extensión correspondiente.
     */
    private String validarTipoRealImagen(MultipartFile archivo) {
        byte[] magicBytes = new byte[12];
        try (InputStream is = archivo.getInputStream()) {
            int read = is.read(magicBytes, 0, 12);
            if (read < 4) {
                throw new BadRequestException("Archivo demasiado pequeño o corrupto.");
            }
        } catch (IOException e) {
            throw new BadRequestException("No se pudo leer el archivo para verificar su tipo.");
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if ((magicBytes[0] & 0xFF) == 0x89 && (magicBytes[1] & 0xFF) == 0x50 &&
            (magicBytes[2] & 0xFF) == 0x4E && (magicBytes[3] & 0xFF) == 0x47) {
            return "png";
        }

        // JPEG: FF D8 FF
        if ((magicBytes[0] & 0xFF) == 0xFF && (magicBytes[1] & 0xFF) == 0xD8 && (magicBytes[2] & 0xFF) == 0xFF) {
            return "jpg";
        }

        // WEBP: "RIFF" .... "WEBP"
        if ((magicBytes[0] & 0xFF) == 'R' && (magicBytes[1] & 0xFF) == 'I' &&
            (magicBytes[2] & 0xFF) == 'F' && (magicBytes[3] & 0xFF) == 'F' &&
            (magicBytes[8] & 0xFF) == 'W' && (magicBytes[9] & 0xFF) == 'E' &&
            (magicBytes[10] & 0xFF) == 'B' && (magicBytes[11] & 0xFF) == 'P') {
            return "webp";
        }

        throw new BadRequestException("El archivo debe ser una imagen válida en formato PNG, JPG o WEBP. Formato detectado no permitido.");
    }

    private TiendaTemaResponse mapToResponse(TiendaTema tema) {
        return TiendaTemaResponse.builder()
                .id(tema.getId())
                .tenantId(tema.getTenant() != null ? tema.getTenant().getId() : null)
                .colorPrimario(tema.getColorPrimario())
                .colorSecundario(tema.getColorSecundario())
                .colorAcento(tema.getColorAcento())
                .colorFondo(tema.getColorFondo())
                .colorTexto(tema.getColorTexto())
                .heroColorInicio(tema.getHeroColorInicio())
                .heroColorFin(tema.getHeroColorFin())
                .heroImagenUrl(tema.getHeroImagenUrl())
                .fuenteTitulos(tema.getFuenteTitulos())
                .fuenteTexto(tema.getFuenteTexto())
                .logoUrl(tema.getLogoUrl())
                .build();
    }
}

