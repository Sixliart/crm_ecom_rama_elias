package com.saas.crm.security.campo;

import com.saas.crm.service.campo.PermisoCampoService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Interceptor global de payloads HTTP en controladores Spring MVC.
 *
 * <p>Inspecciona automáticamente los objetos recibidos en {@code @RequestBody} para validar
 * que el usuario cuente con permiso de {@code EDICION} sobre cualquier campo anotado con
 * {@link CampoProtegido} cuyo valor haya sido suministrado (no nulo).</p>
 */
@ControllerAdvice
@RequiredArgsConstructor
@Slf4j
public class CampoWriteValidationAdvice extends RequestBodyAdviceAdapter {

    private final PermisoCampoService permisoCampoService;

    @Override
    public boolean supports(MethodParameter methodParameter, Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        // Aplica a cualquier RequestBody procesado por Spring MVC
        return true;
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter, Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
        if (body != null) {
            validarObjeto(body, new HashSet<>(), 0);
        }
        return super.afterBodyRead(body, inputMessage, parameter, targetType, converterType);
    }

    private void validarObjeto(Object obj, Set<Object> visitados, int profundidad) {
        if (obj == null || profundidad > 5 || visitados.contains(obj)) {
            return;
        }

        Class<?> clazz = obj.getClass();
        String className = clazz.getName();
        // Ignorar paquetes del JDK o librerías del sistema
        if (className.startsWith("java.") || className.startsWith("jakarta.") || className.startsWith("org.springframework.")) {
            return;
        }

        visitados.add(obj);

        if (obj instanceof Collection<?> collection) {
            for (Object item : collection) {
                if (item != null) {
                    validarObjeto(item, visitados, profundidad + 1);
                }
            }
            return;
        }

        // Inspeccionar Records de Java
        if (clazz.isRecord()) {
            for (RecordComponent rc : clazz.getRecordComponents()) {
                CampoProtegido ann = rc.getAnnotation(CampoProtegido.class);
                try {
                    Object val = rc.getAccessor().invoke(obj);
                    if (ann != null && val != null) {
                        permisoCampoService.validarPermisoEdicionActual(ann.value());
                    }
                    if (val != null) {
                        validarObjeto(val, visitados, profundidad + 1);
                    }
                } catch (AccesoDenegadoCampoException e) {
                    throw e;
                } catch (Exception ignored) {
                }
            }
            return;
        }

        // Inspeccionar clases estándar (POJOs)
        Class<?> actual = clazz;
        while (actual != null && actual != Object.class) {
            for (Field field : actual.getDeclaredFields()) {
                CampoProtegido ann = field.getAnnotation(CampoProtegido.class);
                try {
                    field.setAccessible(true);
                    Object val = field.get(obj);
                    if (ann != null && val != null) {
                        permisoCampoService.validarPermisoEdicionActual(ann.value());
                    }
                    if (val != null) {
                        validarObjeto(val, visitados, profundidad + 1);
                    }
                } catch (AccesoDenegadoCampoException e) {
                    throw e;
                } catch (Exception ignored) {
                }
            }
            actual = actual.getSuperclass();
        }
    }
}

